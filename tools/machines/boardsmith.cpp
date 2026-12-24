// Places and routes one 16x16 circuit board with 1, 2 or 4 copper layers.
//
//   boardsmith SEED SECONDS < problem > layout
//
// Problem (one token stream):
//   signalLayers nets comps
//   per net:   weight          0 for a net carried by a copper plane (never routed)
//   per comp:  dirs fixed x y d  leads {a c net}...  cells {a c}...  x0 y0 x1 y1
//              dirs is a mask of the four directions it may take, the last four numbers
//              the area its leads and body must stay in
//   swaps, then per swap: slots leads {comp lead}...   slots alike in all but place (the
//              gates of a package, the bits of a register): their nets may trade places
// Layout: "P comp x y d", "S comp lead net" (where the swaps left each net), "W layer x y
// dir" (one trace step), "V x y", or "FAIL n".
//
// A placement is annealed on wire length and crowding, then routed by negotiated
// congestion. While nets still share copper, parts are nudged and only the nets this
// touches are routed again, so a tight board settles where a one-shot router gives up.
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <queue>
#include <random>
#include <vector>
using namespace std;

static const int S = 16, PLANE = S * S;
static const int DX[4] = {1, 0, -1, 0}, DY[4] = {0, 1, 0, -1};

struct Lead { int a, c, net; };
struct Comp {
    int dirs, fixed, x, y, d;
    vector<Lead> leads;
    vector<pair<int, int>> cells;
    int x0, y0, x1, y1;
};
struct Pos { int x, y, d; };

static int L, N, C;
static vector<double> weightOf;
static vector<Comp> comps;
static vector<vector<pair<int, int>>> leadsOf;  // {comp, lead} on each net
struct Swap { int slots, width; vector<pair<int, int>> leads; };
static vector<Swap> swaps;
static mt19937 rng;

static double rnd() { return uniform_real_distribution<double>(0, 1)(rng); }
static int pick(int n) { return (int) (rng() % (unsigned) n); }

static void at(const Pos &p, int a, int c, int &x, int &y) {
    int r = (p.d + 1) & 3;
    x = p.x + a * DX[p.d] + c * DX[r];
    y = p.y + a * DY[p.d] + c * DY[r];
}

// trades the nets of two slots; again to undo
static void trade(const Swap &w, int a, int b) {
    for (int k = 0; k < w.width; k++) {
        auto p = w.leads[a * w.width + k], q = w.leads[b * w.width + k];
        int &m = comps[p.first].leads[p.second].net, &n = comps[q.first].leads[q.second].net;
        if (m == n) continue;
        if (m >= 0) *find(leadsOf[m].begin(), leadsOf[m].end(), p) = q;
        if (n >= 0) *find(leadsOf[n].begin(), leadsOf[n].end(), q) = p;
        swap(m, n);
    }
}
static bool alike(const Swap &w, int a, int b) {
    for (int k = 0; k < w.width; k++) {
        auto p = w.leads[a * w.width + k], q = w.leads[b * w.width + k];
        if (comps[p.first].leads[p.second].net != comps[q.first].leads[q.second].net) return false;
    }
    return true;
}

static bool inside(const Comp &k, const Pos &p) {
    int x, y;
    for (auto &q : k.cells) {
        at(p, q.first, q.second, x, y);
        if (x < k.x0 || y < k.y0 || x > k.x1 || y > k.y1) return false;
    }
    for (auto &q : k.leads) {
        at(p, q.a, q.c, x, y);
        if (x < k.x0 || y < k.y0 || x > k.x1 || y > k.y1) return false;
    }
    return true;
}

// ---- placement ----------------------------------------------------------------

struct Placement {
    vector<Pos> pos;
    int body[PLANE];   // how many parts cover each point
    int leadNet[PLANE]; // the net of the lead at each point, -1 none, -2 a lead on no net
    vector<double> netCost;
    double wires = 0;
    int overlap = 0;
    double crowd = 0;

    void stamp(int i, int sign) {
        int x, y;
        for (auto &q : comps[i].cells) {
            at(pos[i], q.first, q.second, x, y);
            int &b = body[y * S + x];
            if (sign > 0) { overlap += b > 0 ? b : 0; b++; } else { b--; overlap -= b > 0 ? b : 0; }
        }
    }
    // what it costs to be boxed in: a lead needs free points beside it for its trace to leave by
    double crowding() {
        fill(leadNet, leadNet + PLANE, -1);
        int x, y;
        for (int i = 0; i < C; i++)
            for (auto &q : comps[i].leads) { at(pos[i], q.a, q.c, x, y); leadNet[y * S + x] = q.net < 0 ? -2 : q.net; }
        double c = 0;
        for (int p = 0; p < PLANE; p++) {
            int n = leadNet[p];
            if (n < 0 || weightOf[n] <= 0) continue;
            int open = 0;
            x = p % S;
            y = p / S;
            for (int d = 0; d < 4; d++) {
                int u = x + DX[d], v = y + DY[d];
                if (u >= 0 && v >= 0 && u < S && v < S && (leadNet[v * S + u] == -1 || leadNet[v * S + u] == n)) open++;
            }
            c += open == 0 ? 25 : open == 1 ? 1.5 : open == 2 ? 0.3 : 0;
        }
        return c + 14 * cutOff();
    }
    // nets no trace can join: rows of leads wall off ground, and only a net's own leads let it through
    int cutOff() {
        static int region[PLANE], stack[PLANE], seenBy[PLANE], serial = 0;
        fill(region, region + PLANE, -1);
        int regions = 0;
        for (int s0 = 0; s0 < PLANE; s0++) {
            if (leadNet[s0] != -1 || region[s0] >= 0) continue;
            int k = 0;
            stack[k++] = s0;
            region[s0] = regions;
            while (k > 0) {
                int p = stack[--k], x = p % S, y = p / S;
                if (x > 0 && leadNet[p - 1] == -1 && region[p - 1] < 0) { region[p - 1] = regions; stack[k++] = p - 1; }
                if (x < S - 1 && leadNet[p + 1] == -1 && region[p + 1] < 0) { region[p + 1] = regions; stack[k++] = p + 1; }
                if (y > 0 && leadNet[p - S] == -1 && region[p - S] < 0) { region[p - S] = regions; stack[k++] = p - S; }
                if (y < S - 1 && leadNet[p + S] == -1 && region[p + S] < 0) { region[p + S] = regions; stack[k++] = p + S; }
            }
            regions++;
        }
        if (regions < 2) return 0;
        static vector<vector<int>> of;
        of.resize(N);
        for (auto &v : of) v.clear();
        for (int p = 0; p < PLANE; p++) if (leadNet[p] >= 0 && weightOf[leadNet[p]] > 0) of[leadNet[p]].push_back(p);
        int cut = 0;
        for (int n = 0; n < N; n++) {
            auto &v = of[n];
            if (v.size() < 2) continue;
            serial++;
            size_t joined = 1;
            // v[0..joined) are joined; each brings in the leads that share a region with it
            for (size_t i = 0; i < joined; i++) {
                int x = v[i] % S, y = v[i] / S;
                for (int d = 0; d < 4; d++) {
                    int u = x + DX[d], w = y + DY[d];
                    if (u < 0 || w < 0 || u >= S || w >= S) continue;
                    int q = w * S + u;
                    bool lead = leadNet[q] == n;
                    if (!lead && leadNet[q] != -1) continue;
                    if (!lead) { if (seenBy[region[q]] == serial) continue; seenBy[region[q]] = serial; }
                    for (size_t j = joined; j < v.size(); j++) {
                        bool meets = lead && v[j] == q;
                        int a = v[j] % S, b = v[j] / S;
                        for (int e = 0; e < 4 && !meets && !lead; e++) {
                            int g = a + DX[e], h = b + DY[e];
                            meets = g >= 0 && h >= 0 && g < S && h < S && region[h * S + g] == region[q] && region[q] >= 0;
                        }
                        if (meets) swap(v[j], v[joined++]);
                    }
                }
            }
            cut += (int) (v.size() - joined);
        }
        return cut;
    }
    double costOf(int n) {
        static int px[256], py[256];
        int k = 0;
        for (auto &e : leadsOf[n]) {
            auto &q = comps[e.first].leads[e.second];
            if (k < 256) { at(pos[e.first], q.a, q.c, px[k], py[k]); k++; }
        }
        if (k < 2) return 0;
        static int dist[256];
        static bool in[256];
        for (int i = 0; i < k; i++) { dist[i] = 1 << 20; in[i] = false; }
        dist[0] = 0;
        int sum = 0;
        for (int s = 0; s < k; s++) {
            int b = -1;
            for (int i = 0; i < k; i++) if (!in[i] && (b < 0 || dist[i] < dist[b])) b = i;
            in[b] = true;
            sum += dist[b];
            for (int i = 0; i < k; i++) if (!in[i]) dist[i] = min(dist[i], abs(px[i] - px[b]) + abs(py[i] - py[b]));
        }
        return sum * weightOf[n];
    }
    void init() {
        memset(body, 0, sizeof body);
        overlap = 0;
        for (int i = 0; i < C; i++) stamp(i, 1);
        crowd = crowding();
        netCost.assign(N, 0);
        wires = 0;
        for (int n = 0; n < N; n++) { netCost[n] = weightOf[n] > 0 ? costOf(n) : 0; wires += netCost[n]; }
    }
};

static bool randomPos(int i, const Pos &from, double reach, Pos &out) {
    const Comp &k = comps[i];
    for (int t = 0; t < 30; t++) {
        Pos p = from;
        if (rnd() < 0.25) p.d = pick(4);
        if (reach >= S) { p.x = pick(S); p.y = pick(S); } else {
            int r = max(1, (int) lround(reach));
            p.x += pick(2 * r + 1) - r;
            p.y += pick(2 * r + 1) - r;
        }
        if (!(k.dirs >> p.d & 1)) continue;
        if (p.x == from.x && p.y == from.y && p.d == from.d) continue;
        if (inside(k, p)) { out = p; return true; }
    }
    return false;
}

static double crowdWeight = 0.35;

static void anneal(Placement &pl, double seconds, double hot) {
    auto t0 = chrono::steady_clock::now();
    vector<int> movable;
    for (int i = 0; i < C; i++) if (!comps[i].fixed) movable.push_back(i);
    if (movable.empty() && swaps.empty()) return;
    vector<int> nets;
    vector<double> old;
    double T = hot;
    for (long it = 0;; it++) {
        if ((it & 255) == 0) {
            double f = chrono::duration<double>(chrono::steady_clock::now() - t0).count() / seconds;
            if (f >= 1) break;
            T = hot * pow(0.03 / hot, f);
        }
        if (!swaps.empty() && (movable.empty() || rnd() < 0.3)) {
            const Swap &w = swaps[pick((int) swaps.size())];
            int a = pick(w.slots), b = pick(w.slots);
            if (a == b || alike(w, a, b)) continue;
            nets.clear();
            for (int s : {a, b}) for (int k = 0; k < w.width; k++) {
                auto p = w.leads[s * w.width + k];
                int n = comps[p.first].leads[p.second].net;
                if (n >= 0 && weightOf[n] > 0) nets.push_back(n);
            }
            sort(nets.begin(), nets.end());
            nets.erase(unique(nets.begin(), nets.end()), nets.end());
            double wires = pl.wires, crowd = pl.crowd;
            trade(w, a, b);
            old.clear();
            for (int n : nets) {
                old.push_back(pl.netCost[n]);
                pl.wires -= pl.netCost[n];
                pl.netCost[n] = pl.costOf(n);
                pl.wires += pl.netCost[n];
            }
            pl.crowd = pl.crowding();
            double delta = pl.wires - wires + crowdWeight * (pl.crowd - crowd);
            if (delta <= 0 || rnd() < exp(-delta / T)) continue;
            trade(w, a, b);
            for (size_t k = 0; k < nets.size(); k++) pl.netCost[nets[k]] = old[k];
            pl.wires = wires;
            pl.crowd = crowd;
            continue;
        }
        int i = movable[pick((int) movable.size())], j = -1;
        Pos pi = pl.pos[i], pj{};
        Pos ni = pi, nj{};
        if (rnd() < 0.2) {
            j = movable[pick((int) movable.size())];
            if (j == i) continue;
            pj = pl.pos[j];
            ni = pj;
            nj = pi;
            if (!(comps[i].dirs >> ni.d & 1)) ni.d = pi.d;
            if (!(comps[j].dirs >> nj.d & 1)) nj.d = pj.d;
            if (!inside(comps[i], ni) || !inside(comps[j], nj)) continue;
        } else if (!randomPos(i, pi, T > 2 ? S : 1 + T * 4, ni)) continue;
        double before = pl.overlap * 40.0 + pl.wires;
        double crowdBefore = pl.crowd;
        pl.stamp(i, -1);
        if (j >= 0) pl.stamp(j, -1);
        pl.pos[i] = ni;
        if (j >= 0) pl.pos[j] = nj;
        pl.stamp(i, 1);
        if (j >= 0) pl.stamp(j, 1);
        pl.crowd = pl.crowding();
        nets.clear();
        for (auto &q : comps[i].leads) if (q.net >= 0 && weightOf[q.net] > 0) nets.push_back(q.net);
        if (j >= 0) for (auto &q : comps[j].leads) if (q.net >= 0 && weightOf[q.net] > 0) nets.push_back(q.net);
        sort(nets.begin(), nets.end());
        nets.erase(unique(nets.begin(), nets.end()), nets.end());
        old.clear();
        for (int n : nets) {
            old.push_back(pl.netCost[n]);
            pl.wires -= pl.netCost[n];
            pl.netCost[n] = pl.costOf(n);
            pl.wires += pl.netCost[n];
        }
        double delta = pl.overlap * 40.0 + pl.wires - before + crowdWeight * (pl.crowd - crowdBefore);
        if (delta <= 0 || rnd() < exp(-delta / T)) continue;
        pl.stamp(i, -1);
        if (j >= 0) pl.stamp(j, -1);
        pl.pos[i] = pi;
        if (j >= 0) pl.pos[j] = pj;
        pl.stamp(i, 1);
        if (j >= 0) pl.stamp(j, 1);
        pl.crowd = crowdBefore;
        for (size_t k = 0; k < nets.size(); k++) {
            pl.wires += old[k] - pl.netCost[nets[k]];
            pl.netCost[nets[k]] = old[k];
        }
    }
}

// ---- routing ------------------------------------------------------------------

struct Route { vector<int> nodes; vector<pair<int, int>> steps; }; // steps: node pairs; a via is a pair on one point

struct Router {
    int hole[PLANE];            // net of the lead at each point, -1 none, -2 a lead on no net
    vector<int> occ;            // nets on each node
    vector<float> history;
    vector<Route> routes;
    vector<vector<int>> terms;  // points of each net
    int overused = 0;

    void setHoles(const Placement &pl) {
        fill(hole, hole + PLANE, -1);
        terms.assign(N, {});
        int x, y;
        for (int i = 0; i < C; i++)
            for (auto &q : comps[i].leads) {
                at(pl.pos[i], q.a, q.c, x, y);
                hole[y * S + x] = q.net < 0 ? -2 : q.net;
                if (q.net >= 0 && weightOf[q.net] > 0) terms[q.net].push_back(y * S + x);
            }
    }
    void reset() {
        occ.assign(PLANE * L, 0);
        history.assign(PLANE * L, 0);
        routes.assign(N, {});
        overused = 0;
    }
    void add(int n, int sign) {
        for (int v : routes[n].nodes) {
            if (sign > 0) { if (occ[v]++ > 0) overused++; } else { if (--occ[v] > 0) overused--; }
        }
        if (sign < 0) { routes[n].nodes.clear(); routes[n].steps.clear(); }
    }
    float price(int v, float pres) const { return (1.f + history[v]) * (1.f + pres * occ[v]); }

    vector<float> dist;
    vector<int> from;
    vector<int> stampOf;
    int stampNow = 0;

    bool route(int n, float pres) {
        auto &t = terms[n];
        Route &r = routes[n];
        if (t.size() < 2) return true;
        static vector<char> inTree, isTerm;
        inTree.assign(PLANE * L, 0);
        isTerm.assign(PLANE, 0);
        vector<int> tree;
        int left = 0;
        for (int p : t) if (!isTerm[p]) { isTerm[p] = 1; left++; }
        int start = t[pick((int) t.size())];
        for (int l = 0; l < L; l++) { inTree[l * PLANE + start] = 1; tree.push_back(l * PLANE + start); }
        isTerm[start] = 0;
        left--;
        dist.resize(PLANE * L);
        from.resize(PLANE * L);
        typedef pair<float, int> Q;
        while (left > 0) {
            fill(dist.begin(), dist.end(), 1e30f);
            priority_queue<Q, vector<Q>, greater<Q>> q;
            for (int v : tree) { dist[v] = 0; from[v] = -1; q.push({0.f, v}); }
            int hit = -1;
            while (!q.empty()) {
                auto [d, v] = q.top();
                q.pop();
                if (d > dist[v]) continue;
                int l = v / PLANE, p = v % PLANE, x = p % S, y = p / S;
                if (isTerm[p]) { hit = v; break; }
                for (int k = 0; k < 4; k++) {
                    int u = x + DX[k], w = y + DY[k];
                    if (u < 0 || w < 0 || u >= S || w >= S) continue;
                    int pp = w * S + u;
                    if (hole[pp] != -1 && hole[pp] != n) continue;
                    int vv = l * PLANE + pp;
                    float nd = d + (hole[pp] == n ? 0.5f : price(vv, pres));
                    if (nd < dist[vv]) { dist[vv] = nd; from[vv] = v; q.push({nd, vv}); }
                }
                if (L > 1 && (hole[p] == n || hole[p] == -1)) {
                    float via = 0;
                    if (hole[p] == -1) { via = 1.5f; for (int m = 0; m < L; m++) if (m != l) via += price(m * PLANE + p, pres) * 0.7f; }
                    for (int m = 0; m < L; m++) if (m != l) {
                        int vv = m * PLANE + p;
                        if (d + via < dist[vv]) { dist[vv] = d + via; from[vv] = v; q.push({d + via, vv}); }
                    }
                }
            }
            if (hit < 0) return false;
            int p = hit % PLANE;
            isTerm[p] = 0;
            left--;
            for (int v = hit; ; v = from[v]) {
                int point = v % PLANE;
                bool lead = hole[point] == n;
                bool via = from[v] >= 0 && from[v] % PLANE == point;
                if (from[v] >= 0) r.steps.push_back({from[v], v});
                if (lead || via) {
                    for (int m = 0; m < L; m++) if (!inTree[m * PLANE + point]) { inTree[m * PLANE + point] = 1; tree.push_back(m * PLANE + point); }
                    if (lead && isTerm[point]) { isTerm[point] = 0; left--; }
                } else if (!inTree[v]) { inTree[v] = 1; tree.push_back(v); }
                if (from[v] < 0) break;
            }
        }
        for (int v : tree) if (hole[v % PLANE] == -1) r.nodes.push_back(v);
        return true;
    }

    // negotiates until no copper is shared or the rounds run out; returns what is left over
    int negotiate(int rounds, float pres, float growth) {
        vector<int> order;
        int best = 1 << 20, stale = 0;
        for (int k = 0; k < rounds; k++) {
            order.clear();
            for (int n = 0; n < N; n++) {
                if (weightOf[n] <= 0 || terms[n].size() < 2) continue;
                bool redo = routes[n].steps.empty();
                if (!redo) for (int v : routes[n].nodes) if (occ[v] > 1) { redo = true; break; }
                if (redo) order.push_back(n);
            }
            if (order.empty()) return 0;
            shuffle(order.begin(), order.end(), rng);
            int boxed = 0;
            for (int n : order) {
                if (!routes[n].nodes.empty() || !routes[n].steps.empty()) add(n, -1);
                if (!route(n, pres)) { routes[n].nodes.clear(); routes[n].steps.clear(); boxed++; continue; }
                add(n, 1);
            }
            if (boxed > 0) return overused + 12 * boxed; // no copper helps a lead walled in by others
            for (int v = 0; v < PLANE * L; v++) if (occ[v] > 1) history[v] += 0.6f * (occ[v] - 1);
            pres = min(pres * growth, 60.f);
            if (overused == 0) return 0;
            if (overused < best) { best = overused; stale = 0; } else if (++stale > 14) break;
        }
        return overused;
    }
};

// ---- main ---------------------------------------------------------------------

int main(int argc, char **argv) {
    int seed = atoi(argv[1]);
    double seconds = atof(argv[2]);
    rng.seed(seed * 7919 + 17);
    if (scanf("%d %d %d", &L, &N, &C) != 3) return 2;
    weightOf.resize(N);
    for (auto &w : weightOf) if (scanf("%lf", &w) != 1) return 2;
    comps.resize(C);
    leadsOf.assign(N, {});
    for (int i = 0; i < C; i++) {
        Comp &k = comps[i];
        int n;
        if (scanf("%d %d %d %d %d %d", &k.dirs, &k.fixed, &k.x, &k.y, &k.d, &n) != 6) return 2;
        k.leads.resize(n);
        for (int l = 0; l < n; l++) {
            Lead &q = k.leads[l];
            if (scanf("%d %d %d", &q.a, &q.c, &q.net) != 3) return 2;
            if (q.net >= 0) leadsOf[q.net].push_back({i, l});
        }
        if (scanf("%d", &n) != 1) return 2;
        k.cells.resize(n);
        for (auto &q : k.cells) if (scanf("%d %d", &q.first, &q.second) != 2) return 2;
        if (scanf("%d %d %d %d", &k.x0, &k.y0, &k.x1, &k.y1) != 4) return 2;
    }
    int groups = 0;
    if (scanf("%d", &groups) != 1) groups = 0;
    swaps.resize(groups);
    for (Swap &w : swaps) {
        if (scanf("%d %d", &w.slots, &w.width) != 2) return 2;
        w.leads.resize(w.slots * w.width);
        for (auto &p : w.leads) if (scanf("%d %d", &p.first, &p.second) != 2) return 2;
    }
    vector<vector<int>> solvedNets;
    auto t0 = chrono::steady_clock::now();
    auto spent = [&] { return chrono::duration<double>(chrono::steady_clock::now() - t0).count(); };
    Placement solved;
    Router solvedRoutes;
    int bestLeft = 1 << 20;
    double bestCopper = 1e30;
    bool any = false;
    int tries = 0;
    double solvedAt = 0;
    while (spent() < seconds) {
        if (any && spent() > solvedAt * 1.6 + 2) break;
        crowdWeight = 0.6 + 1.6 * rnd();
        Placement pl;
        pl.pos.resize(C);
        for (int i = 0; i < C; i++) {
            Comp &k = comps[i];
            if (k.fixed) { pl.pos[i] = {k.x, k.y, k.d}; if (!inside(k, pl.pos[i])) { printf("FAIL fixed part %d off its area\n", i); return 0; } continue; }
            Pos p{8, 8, 0};
            bool ok = false;
            for (int t = 0; t < 20000 && !ok; t++) {
                p = {pick(S), pick(S), pick(4)};
                ok = (k.dirs >> p.d & 1) && inside(k, p);
            }
            if (!ok) { printf("FAIL part %d fits nowhere\n", i); return 0; }
            pl.pos[i] = p;
        }
        pl.init();
        anneal(pl, min((0.8 + C * 0.05) * (1 + tries % 3), seconds * 0.25), 12);
        tries++;
        if (pl.overlap > 0) { bestLeft = min(bestLeft, 5000 + pl.overlap); continue; }
        Router r;
        r.setHoles(pl);
        r.reset();
        int left = r.negotiate(40, 0.5f, 1.35f);
        // nudge parts while nets still share copper
        double until = min(seconds, spent() + max(3.0, seconds * 0.25));
        int bad = 0;
        while (left > 0 && left < 400 && spent() < until && bad < 500) {
            Placement was = pl;
            Router rwas = r;
            // move a part near a shared node, or one of the nets sharing it
            vector<int> hot;
            for (int v = 0; v < PLANE * L; v++) if (r.occ[v] > 1) hot.push_back(v % PLANE);
            vector<int> cand;
            if (!hot.empty()) {
                int h = hot[pick((int) hot.size())];
                for (int i = 0; i < C; i++) {
                    if (comps[i].fixed) continue;
                    int x, y;
                    for (auto &q : comps[i].leads) {
                        at(pl.pos[i], q.a, q.c, x, y);
                        if (abs(x - h % S) + abs(y - h / S) <= 3) { cand.push_back(i); break; }
                    }
                }
            }
            if (cand.empty()) for (int i = 0; i < C; i++) if (!comps[i].fixed) cand.push_back(i);
            if (cand.empty() && swaps.empty()) break;
            const Swap *traded = nullptr;
            int sa = 0, sb = 0;
            if (!swaps.empty() && (cand.empty() || rnd() < 0.35)) {
                for (int t = 0; t < 20 && !traded; t++) {
                    const Swap &w = swaps[pick((int) swaps.size())];
                    sa = pick(w.slots);
                    sb = pick(w.slots);
                    if (sa != sb && !alike(w, sa, sb)) { trade(w, sa, sb); traded = &w; }
                }
            }
            int i = cand.empty() ? 0 : cand[pick((int) cand.size())];
            Pos p;
            bool moved = traded != nullptr;
            for (int t = 0; t < 20 && !moved; t++) {
                if (rnd() < 0.2) {
                    int j = pick(C);
                    if (j == i || comps[j].fixed) continue;
                    Pos a = pl.pos[i], b = pl.pos[j];
                    Pos na = {b.x, b.y, comps[i].dirs >> b.d & 1 ? b.d : a.d}, nb = {a.x, a.y, comps[j].dirs >> a.d & 1 ? a.d : b.d};
                    if (!inside(comps[i], na) || !inside(comps[j], nb)) continue;
                    pl.stamp(i, -1); pl.stamp(j, -1);
                    pl.pos[i] = na; pl.pos[j] = nb;
                    pl.stamp(i, 1); pl.stamp(j, 1);
                    if (pl.overlap == 0) { moved = true; break; }
                    pl.stamp(i, -1); pl.stamp(j, -1);
                    pl.pos[i] = a; pl.pos[j] = b;
                    pl.stamp(i, 1); pl.stamp(j, 1);
                } else if (randomPos(i, pl.pos[i], rnd() < 0.7 ? 1 : 4, p)) {
                    Pos a = pl.pos[i];
                    pl.stamp(i, -1);
                    pl.pos[i] = p;
                    pl.stamp(i, 1);
                    if (pl.overlap == 0) { moved = true; break; }
                    pl.stamp(i, -1);
                    pl.pos[i] = a;
                    pl.stamp(i, 1);
                }
            }
            if (!moved) { bad++; continue; }
            vector<vector<int>> oldTerms = r.terms;
            r.setHoles(pl);
            for (int n = 0; n < N; n++) {
                if (r.routes[n].steps.empty()) continue;
                bool redo = r.terms[n] != oldTerms[n];
                if (!redo) for (int v : r.routes[n].nodes) if (r.hole[v % PLANE] != -1) { redo = true; break; }
                if (redo) r.add(n, -1);
            }
            for (auto &h : r.history) h *= 0.8f;
            int now = r.negotiate(16, 1.0f, 1.4f);
            if (now <= left || rnd() < exp((left - now) / 0.7)) { if (now < left) bad = 0; else bad++; left = now; }
            else { if (traded) trade(*traded, sa, sb); pl = was; r = rwas; bad++; }
        }
        if (left == 0) {
            double copper = 0;
            for (auto &q : r.routes) copper += q.steps.size();
            if (!any) solvedAt = spent();
            if (!any || copper < bestCopper) {
                bestCopper = copper;
                solved = pl;
                solvedRoutes = r;
                solvedNets.clear();
                for (Swap &w : swaps) for (auto &p : w.leads) solvedNets.push_back({p.first, p.second, comps[p.first].leads[p.second].net});
            }
            any = true;
            bestLeft = 0;
        } else if (left < bestLeft) bestLeft = left;
    }
    if (!any) { printf("FAIL %d after %d tries\n", bestLeft, tries); return 0; }
    fprintf(stderr, "solved in %.1f s, %d tries, copper %.0f\n", solvedAt, tries, bestCopper);
    for (int i = 0; i < C; i++) printf("P %d %d %d %d\n", i, solved.pos[i].x, solved.pos[i].y, solved.pos[i].d);
    for (auto &e : solvedNets) printf("S %d %d %d\n", e[0], e[1], e[2]);
    vector<char> hasVia(PLANE, 0);
    vector<char> seen(PLANE * L * 4, 0);
    for (auto &r : solvedRoutes.routes)
        for (auto &s : r.steps) {
            int a = s.first, b = s.second;
            if (a % PLANE == b % PLANE) { if (solvedRoutes.hole[a % PLANE] == -1) hasVia[a % PLANE] = 1; continue; }
            if (a > b) swap(a, b);
            int l = a / PLANE, p = a % PLANE, d = b - a == 1 ? 0 : 1;
            if (seen[(l * PLANE + p) * 4 + d]) continue;
            seen[(l * PLANE + p) * 4 + d] = 1;
            printf("W %d %d %d %d\n", l, p % S, p / S, d);
        }
    for (int p = 0; p < PLANE; p++) if (hasVia[p]) printf("V %d %d\n", p % S, p / S);
}
