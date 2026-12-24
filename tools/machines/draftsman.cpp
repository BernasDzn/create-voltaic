// Places the symbols of a circuit diagram and draws the wires between them.
//
//   draftsman SEED SECONDS < problem > answer
//
// First a rough annealing that only guesses at the wires, then a finer one that really draws
// them after every move: on the lines of a grid, square corners, crossings only straight over.
// Problem, all integers but the last of each way a symbol may stand:
//   gap  symbols nets
//   symbol: type (0 anywhere, 1 on the left edge, 2 on the right edge), ways it may stand
//     way: rects {hard x0 y0 x1 y1} (hard 1; 0 words, which wires may pass; 2 what only words keep off)  pins {x y direction net}  cost
// Answer: "S symbol way x y" for each symbol, "W net x y direction" (0 right, 1 down) for each step of wire.
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <numeric>
#include <random>
#include <set>
#include <vector>
using namespace std;

static const int DX[4] = {1, 0, -1, 0}, DY[4] = {0, 1, 0, -1};
static const int MASK = (1 << 14) - 1; // costs still open at one time never lie further apart
static const int STEP = 1, BEND = 4, CROSS = 12, LABEL = 20, JOINT = 2, LOST = 4000;
struct Rect { int hard, x0, y0, x1, y1; };
struct Pin { int x, y, d, net; };
struct Way { vector<Rect> r; vector<Pin> p; double cost; int x0, y0, x1, y1; };
struct Sym { int type; vector<Way> w; };
struct At { int w, x, y; };

static vector<Sym> S;
static int nets, gap_;
static vector<vector<pair<int, int>>> netPins; // net: (symbol, pin)
static mt19937 rng;
static double wide = 2, tall = 1.3;     // what a step of width costs, and one of height beside it
static int rnd(int n) { return (int) (rng() % (unsigned) n); }
static double u01() { return rng() / 4294967296.0; }
static double now() {
    static auto t0 = chrono::steady_clock::now();
    return chrono::duration<double>(chrono::steady_clock::now() - t0).count();
}

static bool clash(const Way &a, int ax, int ay, const Way &b, int bx, int by) {
    if (ax + a.x1 + gap_ < bx + b.x0 || bx + b.x1 + gap_ < ax + a.x0 || ay + a.y1 + gap_ < by + b.y0 || by + b.y1 + gap_ < ay + a.y0)
        return false;
    for (auto &r : a.r)
        for (auto &q : b.r) {
            if ((r.hard == 2 && q.hard) || (q.hard == 2 && r.hard)) continue;
            int g = r.hard && q.hard ? gap_ : 1;
            if (ax + r.x1 + g > bx + q.x0 && bx + q.x1 + g > ax + r.x0 && ay + r.y1 + g > by + q.y0 && by + q.y1 + g > ay + r.y0)
                return true;
        }
    return false;
}

// ---- the rough stage -------------------------------------------------------------------

struct Seg { int x0, y0, x1, y1, net, a, b; };

static inline int edgeCost(int ax, int ay, int ad, int bx, int by, int bd) {
    int px = ax + DX[ad], py = ay + DY[ad], qx = bx + DX[bd], qy = by + DY[bd];
    int dx = qx - px, dy = qy - py, c = abs(dx) + abs(dy);
    int fa = dx * DX[ad] + dy * DY[ad], fb = -(dx * DX[bd] + dy * DY[bd]); // how far on, each way
    if (fa < 0) c += 2 * BEND;
    if (fb < 0) c += 2 * BEND;
    if ((ad ^ bd) & 1) c += BEND;
    else if (ad != bd) c += (ad & 1 ? dx : dy) == 0 ? 0 : 2 * BEND;
    else c += 2 * BEND;
    return c;
}

static inline long long orient(int ax, int ay, int bx, int by, int cx, int cy) {
    return (long long) (bx - ax) * (cy - ay) - (long long) (by - ay) * (cx - ax);
}
static inline bool crosses(const Seg &s, const Seg &t) {
    if (max(s.x0, s.x1) < min(t.x0, t.x1) || max(t.x0, t.x1) < min(s.x0, s.x1) || max(s.y0, s.y1) < min(t.y0, t.y1)
        || max(t.y0, t.y1) < min(s.y0, s.y1)) return false;
    long long a = orient(s.x0, s.y0, s.x1, s.y1, t.x0, t.y0), b = orient(s.x0, s.y0, s.x1, s.y1, t.x1, t.y1);
    long long c = orient(t.x0, t.y0, t.x1, t.y1, s.x0, s.y0), d = orient(t.x0, t.y0, t.x1, t.y1, s.x1, s.y1);
    return ((a > 0) != (b > 0)) && ((c > 0) != (d > 0));
}
static inline bool through(const Seg &s, int x0, int y0, int x1, int y1) {
    if (max(s.x0, s.x1) < x0 || min(s.x0, s.x1) > x1 || max(s.y0, s.y1) < y0 || min(s.y0, s.y1) > y1) return false;
    if (s.x0 >= x0 && s.x0 <= x1 && s.y0 >= y0 && s.y0 <= y1) return true;
    Seg d1{x0, y0, x1, y1, 0, 0, 0}, d2{x0, y1, x1, y0, 0, 0, 0};
    return crosses(s, d1) || crosses(s, d2);
}

static void edges(vector<At> &at) { // puts the ports on the edges
    int lo = 1 << 20, hi = -(1 << 20);
    for (size_t i = 0; i < S.size(); i++)
        if (!S[i].type) {
            const Way &w = S[i].w[at[i].w];
            lo = min(lo, at[i].x + w.x0);
            hi = max(hi, at[i].x + w.x1);
        }
    if (lo > hi) lo = 0, hi = 10;
    int lw = 0, rw = 0;
    for (size_t i = 0; i < S.size(); i++)
        if (S[i].type) (S[i].type == 1 ? lw : rw) = max(S[i].type == 1 ? lw : rw, S[i].w[0].x1 - S[i].w[0].x0);
    for (size_t i = 0; i < S.size(); i++)
        if (S[i].type) at[i].x = S[i].type == 1 ? lo - lw - 4 : hi + rw + 4;
}

static vector<Seg> segs;
static double rough(vector<At> &at, double tight) {
    edges(at);
    double c = 0;
    int n = (int) S.size();
    int x0 = 1 << 20, y0 = 1 << 20, x1 = -x0, y1 = -y0;
    for (int i = 0; i < n; i++) {
        const Way &a = S[i].w[at[i].w];
        c += a.cost;
        x0 = min(x0, at[i].x + a.x0), x1 = max(x1, at[i].x + a.x1), y0 = min(y0, at[i].y + a.y0), y1 = max(y1, at[i].y + a.y1);
        for (int j = i + 1; j < n; j++) {
            const Way &b = S[j].w[at[j].w];
            if (clash(a, at[i].x, at[i].y, b, at[j].x, at[j].y)) {
                int ox = min(at[i].x + a.x1, at[j].x + b.x1) - max(at[i].x + a.x0, at[j].x + b.x0) + gap_ + 1;
                int oy = min(at[i].y + a.y1, at[j].y + b.y1) - max(at[i].y + a.y0, at[j].y + b.y0) + gap_ + 1;
                c += tight * (4 + min(ox, oy));
            }
        }
    }
    c += wide * ((x1 - x0) + tall * (y1 - y0));
    segs.clear();
    static vector<int> px, py, pd, ps, best, from;
    static vector<char> in;
    for (int k = 0; k < nets; k++) {
        auto &P = netPins[k];
        int m = (int) P.size();
        if (m < 2) continue;
        px.resize(m), py.resize(m), pd.resize(m), ps.resize(m);
        for (int i = 0; i < m; i++) {
            const At &a = at[P[i].first];
            const Pin &p = S[P[i].first].w[a.w].p[P[i].second];
            px[i] = a.x + p.x, py[i] = a.y + p.y, pd[i] = p.d, ps[i] = P[i].first;
        }
        best.assign(m, 1 << 28), from.assign(m, 0), in.assign(m, 0);
        int cur = 0;
        in[0] = 1;
        for (int step = 1; step < m; step++) {
            int next = -1;
            for (int j = 0; j < m; j++)
                if (!in[j]) {
                    int e = edgeCost(px[cur], py[cur], pd[cur], px[j], py[j], pd[j]);
                    if (e < best[j]) best[j] = e, from[j] = cur;
                    if (next < 0 || best[j] < best[next]) next = j;
                }
            in[next] = 1;
            c += best[next];
            int f = from[next];
            segs.push_back({px[f] + DX[pd[f]], py[f] + DY[pd[f]], px[next] + DX[pd[next]], py[next] + DY[pd[next]], k, ps[f], ps[next]});
            cur = next;
        }
    }
    int e = (int) segs.size(), cr = 0, thr = 0;
    for (int i = 0; i < e; i++) {
        for (int j = i + 1; j < e; j++)
            if (segs[i].net != segs[j].net && crosses(segs[i], segs[j])) cr++;
        for (int j = 0; j < n; j++) {
            const Way &w = S[j].w[at[j].w];
            for (auto &r : w.r)
                if (r.hard == 1 && through(segs[i], at[j].x + r.x0, at[j].y + r.y0, at[j].x + r.x1, at[j].y + r.y1)) {
                    thr++;
                    break;
                }
        }
    }
    return c + 9.0 * cr + 7.0 * thr;
}

static void anneal(vector<At> &at, double seconds) {
    int n = (int) S.size();
    vector<int> loose, ports;
    for (int i = 0; i < n; i++) (S[i].type ? ports : loose).push_back(i);
    double span = 6;
    for (auto &s : S) if (!s.type) span += sqrt((s.w[0].x1 - s.w[0].x0 + 4.0) * (s.w[0].y1 - s.w[0].y0 + 4.0)) ;
    span = max(12.0, span / 2);
    double t0 = now(), T0 = 60, T1 = 0.7;
    double cost = rough(at, 10), bestCost = 1e18;
    vector<At> best = at, old;
    for (long it = 0;; it++) {
        static double f = 0, T = T0, tight = 6;
        if (it % 64 == 0) {
            f = (now() - t0) / seconds;
            if (f >= 1) break;
            T = T0 * pow(T1 / T0, f);
            tight = 6 + 60 * f;
            cost = rough(at, tight);
            if (bestCost < 1e17 && it % 4096 == 0) bestCost = rough(best, tight);
        }
        old = at;
        double r = u01();
        int reach = max(1, (int) (span * (1 - f) * 0.6));
        if (r < 0.32 || loose.empty()) {
            int i = rnd(n);
            if (!S[i].type) at[i].x += rnd(2 * reach + 1) - reach;
            at[i].y += rnd(2 * reach + 1) - reach;
        } else if (r < 0.62) { // stands so that a wire of its own runs straight
            int i = rnd(n);
            const Way &w = S[i].w[at[i].w];
            if (w.p.empty()) continue;
            const Pin &p = w.p[rnd((int) w.p.size())];
            auto &P = netPins[p.net];
            auto o = P[rnd((int) P.size())];
            if (o.first == i) continue;
            const Pin &q = S[o.first].w[at[o.first].w].p[o.second];
            int g = 1 + rnd(5), qx = at[o.first].x + q.x, qy = at[o.first].y + q.y;
            if (S[i].type) at[i].y = qy - p.y;
            else if (rnd(4) == 0) (rnd(2) ? at[i].x : at[i].y) = rnd(2) ? qx - p.x : qy - p.y;
            else at[i].x = qx + DX[q.d] * g - p.x, at[i].y = qy + DY[q.d] * g - p.y;
        } else if (r < 0.78) {
            int i = rnd(n), j = rnd(n);
            if (i == j || S[i].type != S[j].type) continue;
            swap(at[i].x, at[j].x), swap(at[i].y, at[j].y);
        } else if (r < 0.92) {
            int i = rnd(n);
            if (S[i].w.size() < 2) continue;
            at[i].w = rnd((int) S[i].w.size());
        } else { // everything beyond a line
            int i = rnd(n), by = rnd(2 * min(reach, 8) + 1) - min(reach, 8), ax = rnd(2);
            int c = ax ? at[i].y : at[i].x;
            for (int j = 0; j < n; j++) if ((ax ? at[j].y : at[j].x) >= c) (ax ? at[j].y : at[j].x) += by;
        }
        double c = rough(at, tight);
        if (c <= cost || u01() < exp((cost - c) / T)) {
            cost = c;
            if (f > 0.6 && c < bestCost) bestCost = c, best = at;
        } else at = old;
    }
    at = best;
    edges(at);
}

// ---- drawing the wires ------------------------------------------------------------------

struct Sheet {
    int W, H;
    int left = 0, right = 0;             // nothing gets past the ports on either edge
    vector<short> he, ve, body, label;   // which net runs on the step right / down from a point; how many symbols cover it
    vector<At> at;
    vector<vector<int>> wire;            // net: steps, point * 2 + (down)
    vector<int> lost, mine;              // net: pins it couldn't reach, what it costs without its crossings
    int crossings = 0;
    vector<int> stamp, dist, prev, tree;
    int version = 0, treeVersion = 0;
    vector<vector<int>> bucket = vector<vector<int>>(MASK + 1);
    vector<int> touched;

    void size(int w, int h) {
        W = w, H = h;
        he.assign(W * H, 0), ve.assign(W * H, 0), body.assign(W * H, 0), label.assign(W * H, 0);
        stamp.assign(W * H * 4, 0), dist.assign(W * H * 4, 0), prev.assign(W * H * 4, 0), tree.assign(W * H, 0);
        wire.assign(nets, {}), lost.assign(nets, 0), mine.assign(nets, 0);
        version = treeVersion = 0;
    }
    void bound() {
        left = 0, right = W - 1;
        for (size_t i = 0; i < S.size(); i++) {
            const Way &w = S[i].w[0];
            if (S[i].type == 1) left = max(left, at[i].x + w.x0);
            if (S[i].type == 2) right = min(right, at[i].x + w.x1);
        }
    }
    bool fits(int i) const {
        const Way &w = S[i].w[at[i].w];
        int in = S[i].type ? 0 : 2;
        return at[i].x + w.x0 >= left + in && at[i].y + w.y0 > 0 && at[i].x + w.x1 <= right - in && at[i].y + w.y1 < H - 1;
    }
    void put(int i, int by) {
        const Way &w = S[i].w[at[i].w];
        for (auto &r : w.r)
            for (int y = r.y0; y <= r.y1 && r.hard < 2; y++)
                for (int x = r.x0; x <= r.x1; x++) (r.hard ? body : label)[(at[i].y + y) * W + at[i].x + x] += by;
    }
    inline int arm(int p, int d) const {
        switch (d) {
            case 0: return he[p];
            case 1: return ve[p];
            case 2: return he[p - 1];
            default: return ve[p - W];
        }
    }
    // the foreign arms at a point, as bits; own ones too when told
    inline int foreign(int p, int net) const {
        int m = 0;
        for (int d = 0; d < 4; d++) { int a = arm(p, d); if (a && a != net + 1) m |= 1 << d; }
        return m;
    }
    void rip(int k) {
        for (int e : wire[k]) (e & 1 ? ve : he)[e >> 1] = 0;
        crossings -= over(k);
        wire[k].clear();
        lost[k] = mine[k] = 0;
    }
    // crossings of a net with those that are drawn; asked after its steps are taken off or before they are put on
    int over(int k) {
        int c = 0;
        treeVersion++;
        for (int e : wire[k])
            for (int p : {e >> 1, (e >> 1) + (e & 1 ? W : 1)}) {
                if (tree[p] == treeVersion) continue;
                tree[p] = treeVersion;
                if (foreign(p, k)) c++;
            }
        return c;
    }
    void lay(int k) {
        crossings += over(k);
        for (int e : wire[k]) (e & 1 ? ve : he)[e >> 1] = (short) (k + 1);
    }
    void draw(int k) {
        auto &P = netPins[k];
        int m = (int) P.size();
        if (m < 2) return;
        vector<int> pp(m), pd(m), todo;
        for (int i = 0; i < m; i++) {
            const At &a = at[P[i].first];
            const Pin &p = S[P[i].first].w[a.w].p[P[i].second];
            pp[i] = (a.y + p.y) * W + a.x + p.x, pd[i] = p.d;
        }
        int first = rnd(m);
        vector<pair<int, int>> have{{pp[first], pd[first]}}; // points of the tree, with the one way out or -1
        for (int i = 0; i < m; i++) if (i != first) todo.push_back(i);
        treeVersion++;
        int tv = treeVersion;
        tree[pp[first]] = tv;
        int cost = 0;
        while (!todo.empty()) {
            int tx0 = W, ty0 = H, tx1 = 0, ty1 = 0;
            for (int i : todo) {
                int x = pp[i] % W, y = pp[i] / W;
                tx0 = min(tx0, x), tx1 = max(tx1, x), ty0 = min(ty0, y), ty1 = max(ty1, y);
            }
            auto ahead = [&](int p) {
                int x = p % W, y = p / W;
                return (x < tx0 ? tx0 - x : x > tx1 ? x - tx1 : 0) + (y < ty0 ? ty0 - y : y > ty1 ? y - ty1 : 0);
            };
            version++;
            for (int b : touched) bucket[b].clear();
            touched.clear();
            int waiting = 0, base = 1 << 28;
            auto push = [&](int s, int d, int from) {
                if (stamp[s] == version && dist[s] <= d) return;
                stamp[s] = version, dist[s] = d, prev[s] = from;
                int f = d + ahead(s >> 2);
                if (bucket[f & MASK].empty()) touched.push_back(f & MASK);
                bucket[f & MASK].push_back(s);
                waiting++;
                if (f < base) base = f;
            };
            // a state is (point, direction it was reached in): the first ones leave the tree
            for (auto &h : have) {
                int p = h.first;
                if (h.second < 0 && foreign(p, k)) continue;
                for (int d = 0; d < 4; d++) {
                    if (h.second >= 0 && h.second != d) continue;
                    push(p * 4 + d, h.second < 0 ? JOINT : 0, -1);
                }
            }
            int end = -1, hit = -1;
            while (waiting) {
                auto &b = bucket[base & MASK];
                if (b.empty()) { base++; continue; }
                int s = b.back();
                b.pop_back();
                waiting--;
                int p = s >> 2, d = s & 3, g = dist[s];
                if (g + ahead(p) != base) continue; // an older, dearer visit
                if (prev[s] != -1) {
                    for (int i : todo) if (pp[i] == p) { if ((pd[i] ^ 2) == d) hit = i; break; }
                    if (hit >= 0) { end = s; break; }
                    if (body[p]) continue;
                }
                int f = prev[s] == -1 ? 0 : foreign(p, k);
                for (int e = 0; e < 4; e++) {
                    if (prev[s] == -1 ? e != d : (e ^ 2) == d || (f && e != d)) continue;
                    int q = p + DX[e] + DY[e] * W, x = q % W, y = q / W;
                    if (x <= left || y < 1 || x >= right || y >= H - 1 || tree[q] == tv) continue;
                    int c = STEP + (e != d ? BEND : 0);
                    if (body[q]) {
                        bool goal = false;
                        for (int i : todo) if (pp[i] == q && (pd[i] ^ 2) == e) goal = true;
                        if (!goal) continue;
                    } else {
                        int o = foreign(q, k);
                        if (o) {
                            if (e & 1 ? o != 5 : o != 10) continue; // only straight over a straight one
                            c += CROSS;
                        }
                        if (label[q]) c += LABEL;
                    }
                    push(q * 4 + e, g + c, s);
                }
            }
            if (end < 0) {
                lost[k] = (int) todo.size();
                break;
            }
            cost += dist[end];
            // walk back
            int s = end;
            while (prev[s] != -1) {
                int o = prev[s], a = o >> 2, b = s >> 2;
                wire[k].push_back(b == a + 1 ? a * 2 : b == a - 1 ? b * 2 : b == a + W ? a * 2 + 1 : b * 2 + 1);
                if (tree[b] != tv) {
                    tree[b] = tv;
                    have.push_back({b, b == pp[hit] ? -2 : -1});
                }
                s = o;
            }
            // pins are only left the way they point, and once a wire is on one it is used
            for (auto &h : have) if (h.first == pp[hit]) h.second = 9;
            for (int i = 0; i < m; i++) if (pp[i] == (s >> 2)) for (auto &h : have) if (h.first == pp[i]) h.second = 9;
            todo.erase(find(todo.begin(), todo.end(), hit));
        }
        mine[k] = cost + LOST * lost[k] - CROSS * over(k); // the search had the crossings in its cost; lay() counts them
        lay(k);
    }
    double total() const {
        double c = CROSS * (double) crossings;
        for (int k = 0; k < nets; k++) c += mine[k];
        int x0 = W, y0 = H, x1 = 0, y1 = 0;
        for (size_t i = 0; i < S.size(); i++) {
            const Way &w = S[i].w[at[i].w];
            c += w.cost;
            x0 = min(x0, at[i].x + w.x0), x1 = max(x1, at[i].x + w.x1), y0 = min(y0, at[i].y + w.y0), y1 = max(y1, at[i].y + w.y1);
        }
        return c + wide * ((x1 - x0) + tall * (y1 - y0));
    }
    // The nets that a symbol's body would lie on.
    void under(int i, vector<char> &hit) const {
        const Way &w = S[i].w[at[i].w];
        for (auto &r : w.r)
            if (r.hard == 1)
                for (int y = r.y0; y <= r.y1; y++)
                    for (int x = r.x0; x <= r.x1; x++) {
                        int p = (at[i].y + y) * W + at[i].x + x;
                        for (int d = 0; d < 4; d++) { int a = arm(p, d); if (a) hit[a - 1] = 1; }
                    }
    }
};

static bool overlaps(const vector<At> &at, int i) {
    const Way &a = S[i].w[at[i].w];
    for (size_t j = 0; j < S.size(); j++)
        if ((int) j != i && clash(a, at[i].x, at[i].y, S[j].w[at[j].w], at[j].x, at[j].y)) return true;
    return false;
}

// Moves a clashing arrangement apart, nearest free place first.
static void part(vector<At> &at) {
    vector<int> order(S.size());
    for (size_t i = 0; i < S.size(); i++) order[i] = (int) i;
    sort(order.begin(), order.end(), [&](int a, int b) {
        auto size = [&](int i) { auto &w = S[i].w[at[i].w]; return (w.x1 - w.x0 + 1) * (w.y1 - w.y0 + 1); };
        return size(a) > size(b);
    });
    vector<int> done;
    for (int i : order) {
        auto free = [&]() {
            for (int j : done) if (clash(S[i].w[at[i].w], at[i].x, at[i].y, S[j].w[at[j].w], at[j].x, at[j].y)) return false;
            return true;
        };
        At home = at[i];
        for (int r = 0; !free(); r++) {
            bool ok = false;
            for (int dy = -r; dy <= r && !ok; dy++)
                for (int dx = -r; dx <= r && !ok; dx++) {
                    if (max(abs(dx), abs(dy)) != r || (S[i].type && dx)) continue;
                    at[i].x = home.x + dx, at[i].y = home.y + dy;
                    ok = free();
                }
            if (!ok) at[i] = home;
        }
        done.push_back(i);
    }
}

static const int MARGIN = 14;
static void open(Sheet &s, vector<At> at) {
    int x0 = 1 << 20, y0 = 1 << 20, x1 = -x0, y1 = -y0;
    for (size_t i = 0; i < S.size(); i++) {
        const Way &w = S[i].w[at[i].w];
        x0 = min(x0, at[i].x + w.x0), x1 = max(x1, at[i].x + w.x1), y0 = min(y0, at[i].y + w.y0), y1 = max(y1, at[i].y + w.y1);
    }
    for (auto &a : at) a.x += MARGIN - x0, a.y += MARGIN - y0;
    s.size(x1 - x0 + 2 * MARGIN + 1, y1 - y0 + 2 * MARGIN + 1);
    s.at = at;
    s.crossings = 0;
    for (size_t i = 0; i < S.size(); i++) s.put((int) i, 1);
    s.bound();
}

static void drawAll(Sheet &s, int rounds, double until) {
    vector<int> order;
    for (int k = 0; k < nets; k++) if (netPins[k].size() > 1) order.push_back(k);
    auto span = [&](int k) {
        int x0 = 1 << 20, y0 = x0, x1 = -x0, y1 = -x0;
        for (auto &q : netPins[k]) {
            const At &a = s.at[q.first];
            const Pin &p = S[q.first].w[a.w].p[q.second];
            x0 = min(x0, a.x + p.x), x1 = max(x1, a.x + p.x), y0 = min(y0, a.y + p.y), y1 = max(y1, a.y + p.y);
        }
        return x1 - x0 + y1 - y0;
    };
    sort(order.begin(), order.end(), [&](int a, int b) { return span(a) < span(b); });
    for (int k : order) if (s.wire[k].empty()) s.draw(k);
    for (int r = 0; r < rounds && now() < until; r++) {
        bool better = false;
        for (int k : order) {
            double was = s.mine[k] + CROSS * (double) s.over(k);
            auto keep = s.wire[k];
            int m = s.mine[k], l = s.lost[k];
            s.rip(k);
            s.draw(k);
            double is = s.mine[k] + CROSS * (double) s.over(k);
            if (is > was) {
                s.rip(k);
                s.wire[k] = keep, s.mine[k] = m, s.lost[k] = l;
                s.lay(k);
            } else if (is < was) better = true;
        }
        if (!better && r > 1) break;
    }
}

// Takes out the rows and columns where nothing happens but wires that go straight on.
static bool shrink(Sheet &s, vector<At> &out) {
    int W = s.W, H = s.H;
    auto spare = [&](bool column, int c) {
        for (int o = 0; o < (column ? H : W); o++) {
            int p = column ? o * W + c : c * W + o;
            if (column ? s.arm(p, 1) || (o && s.arm(p, 3)) : s.arm(p, 0) || (o && s.arm(p, 2))) return false;
        }
        vector<At> at = s.at;
        for (size_t i = 0; i < S.size(); i++) {
            const Way &w = S[i].w[at[i].w];
            int lo = (column ? at[i].x + w.x0 : at[i].y + w.y0), hi = (column ? at[i].x + w.x1 : at[i].y + w.y1);
            if (lo <= c && hi >= c) return false;
            if (lo > c) (column ? at[i].x : at[i].y)--;
        }
        for (size_t i = 0; i < S.size(); i++) if (overlaps(at, (int) i)) return false;
        out = at;
        return true;
    };
    for (int c = 1; c < W - 1; c++) if (spare(true, c)) {
        // a column outside everything is no gain
        bool inside = false, before = false;
        for (size_t i = 0; i < S.size(); i++) (s.at[i].x + S[i].w[s.at[i].w].x0 > c ? inside : before) = true;
        if (!inside || !before) continue;
        vector<vector<int>> wire = s.wire;
        for (auto &v : wire) {
            vector<int> n;
            for (int e : v) {
                int x = (e >> 1) % W, y = (e >> 1) / W;
                if (!(e & 1) && x == c) continue; // the two steps over the column become one
                if (x > c) x--;
                n.push_back((y * W + x) * 2 + (e & 1));
            }
            v = n;
        }
        for (int k = 0; k < nets; k++) s.mine[k] -= (int) (s.wire[k].size() - wire[k].size());
        for (size_t i = 0; i < S.size(); i++) s.put((int) i, -1);
        fill(s.he.begin(), s.he.end(), 0), fill(s.ve.begin(), s.ve.end(), 0);
        s.at = out;
        for (size_t i = 0; i < S.size(); i++) s.put((int) i, 1);
        s.bound();
        s.wire = wire;
        for (int k = 0; k < nets; k++) for (int e : wire[k]) (e & 1 ? s.ve : s.he)[e >> 1] = (short) (k + 1);
        return true;
    }
    for (int c = 1; c < H - 1; c++) if (spare(false, c)) {
        bool inside = false, before = false;
        for (size_t i = 0; i < S.size(); i++) (s.at[i].y + S[i].w[s.at[i].w].y0 > c ? inside : before) = true;
        if (!inside || !before) continue;
        vector<vector<int>> wire = s.wire;
        for (auto &v : wire) {
            vector<int> n;
            for (int e : v) {
                int x = (e >> 1) % W, y = (e >> 1) / W;
                if ((e & 1) && y == c) continue;
                if (y > c) y--;
                n.push_back((y * W + x) * 2 + (e & 1));
            }
            v = n;
        }
        for (int k = 0; k < nets; k++) s.mine[k] -= (int) (s.wire[k].size() - wire[k].size());
        for (size_t i = 0; i < S.size(); i++) s.put((int) i, -1);
        fill(s.he.begin(), s.he.end(), 0), fill(s.ve.begin(), s.ve.end(), 0);
        s.at = out;
        for (size_t i = 0; i < S.size(); i++) s.put((int) i, 1);
        s.bound();
        s.wire = wire;
        for (int k = 0; k < nets; k++) for (int e : wire[k]) (e & 1 ? s.ve : s.he)[e >> 1] = (short) (k + 1);
        return true;
    }
    return false;
}

static void squeeze(Sheet &s) {
    vector<At> out;
    while (shrink(s, out)) {}
}

static void refine(Sheet &s, double seconds) {
    int n = (int) S.size();
    double t0 = now(), T0 = 14, T1 = 0.4, cost = s.total();
    vector<char> hit(nets);
    vector<vector<int>> of(n);
    for (int k = 0; k < nets; k++) for (auto &q : netPins[k]) if (netPins[k].size() > 1) of[q.first].push_back(k);
    vector<At> bestAt = s.at;
    vector<vector<int>> bestWire = s.wire;
    vector<int> bestMine = s.mine, bestLost = s.lost;
    double best = cost;
    int bestCross = s.crossings;
    long tries = 0;
    double squeezed = 0;
    auto load = [&]() {
        for (int i = 0; i < n; i++) s.put(i, -1);
        s.at = bestAt;
        for (int i = 0; i < n; i++) s.put(i, 1);
        s.bound();
        fill(s.he.begin(), s.he.end(), 0), fill(s.ve.begin(), s.ve.end(), 0);
        s.wire = bestWire, s.mine = bestMine, s.lost = bestLost, s.crossings = bestCross;
        for (int k = 0; k < nets; k++) for (int e : s.wire[k]) (e & 1 ? s.ve : s.he)[e >> 1] = (short) (k + 1);
        cost = best;
    };
    auto keep = [&]() { bestAt = s.at, bestWire = s.wire, bestMine = s.mine, bestLost = s.lost, bestCross = s.crossings, best = cost; };
    for (;; tries++) {
        double f = (now() - t0) / seconds;
        if (f >= 1) break;
        double T = T0 * pow(T1 / T0, f);
        if (f > squeezed + 0.1) {
            squeezed = f;
            squeeze(s);
            cost = s.total();
            if (cost < best) keep();
        }
        vector<pair<int, At>> moved;
        auto move = [&](int i, At to) { moved.push_back({i, s.at[i]}); s.put(i, -1); s.at[i] = to; };
        double r = u01() * (nets ? 1 : 0.88);
        int i = rnd(n), only = -1;
        At a = s.at[i];
        if (r < 0.35) {
            int d = rnd(4), by = 1 + rnd(rnd(3) ? 2 : 6);
            if (S[i].type) d |= 1;
            a.x += DX[d] * by, a.y += DY[d] * by;
            move(i, a);
        } else if (r < 0.6) {
            const Way &w = S[i].w[a.w];
            if (w.p.empty()) continue;
            const Pin &p = w.p[rnd((int) w.p.size())];
            auto &P = netPins[p.net];
            auto o = P[rnd((int) P.size())];
            if (o.first == i) continue;
            const Pin &q = S[o.first].w[s.at[o.first].w].p[o.second];
            int qx = s.at[o.first].x + q.x, qy = s.at[o.first].y + q.y;
            if (S[i].type) a.y = qy - p.y;
            else if (rnd(2)) { if (p.d & 1) a.x = qx - p.x; else a.y = qy - p.y; }
            else { int g = 1 + rnd(4); a.x = qx + DX[q.d] * g - p.x, a.y = qy + DY[q.d] * g - p.y; }
            if (a.x == s.at[i].x && a.y == s.at[i].y) continue;
            move(i, a);
        } else if (r < 0.7) {
            if (S[i].w.size() < 2) continue;
            a.w = rnd((int) S[i].w.size());
            if (rnd(2)) a.x += rnd(5) - 2, a.y += rnd(5) - 2;
            if (a.w == s.at[i].w) continue;
            move(i, a);
        } else if (r < 0.8) {
            int j = rnd(n);
            if (i == j || S[i].type != S[j].type) continue;
            At b = s.at[j];
            swap(a.x, b.x), swap(a.y, b.y);
            move(i, a), move(j, b);
        } else if (r < 0.88) { // a few that belong together
            int d = rnd(4), by = 1 + rnd(3);
            set<int> group{i};
            for (int g = 0, m = 1 + rnd(4); g < m && !of[i].empty(); g++) {
                auto &P = netPins[of[i][rnd((int) of[i].size())]];
                group.insert(P[rnd((int) P.size())].first);
            }
            for (int j : group) {
                if (S[j].type && !(d & 1)) continue;
                At b = s.at[j];
                b.x += DX[d] * by, b.y += DY[d] * by;
                move(j, b);
            }
        } else {
            only = rnd(nets);
            if (netPins[only].size() < 2) continue;
        }
        bool ok = true;
        for (auto &m : moved) if (!s.fits(m.first)) ok = false;
        if (ok) for (auto &m : moved) if (overlaps(s.at, m.first)) { ok = false; break; }
        if (!ok) {
            for (int q = (int) moved.size() - 1; q >= 0; q--) s.at[moved[q].first] = moved[q].second;
            for (auto &m : moved) s.put(m.first, 1);
            continue;
        }
        for (auto &m : moved) s.put(m.first, 1);
        fill(hit.begin(), hit.end(), 0);
        if (only >= 0) {
            hit[only] = 1;
            if (rnd(2)) { // and one that is in its way
                for (int e : s.wire[only]) { int o = s.foreign(e >> 1, only); if (o && rnd(3) == 0) { for (int d = 0; d < 4; d++) { int z = s.arm(e >> 1, d); if (z && z != only + 1) hit[z - 1] = 1; } break; } }
            }
        }
        for (auto &m : moved) {
            for (int k : of[m.first]) hit[k] = 1;
            s.under(m.first, hit);
        }
        vector<int> redo;
        for (int k = 0; k < nets; k++) if (hit[k] && netPins[k].size() > 1) redo.push_back(k);
        struct Kept { int k, mine, lost; vector<int> wire; };
        vector<Kept> kept;
        for (int k : redo) { kept.push_back({k, s.mine[k], s.lost[k], s.wire[k]}); s.rip(k); }
        shuffle(redo.begin(), redo.end(), rng);
        stable_sort(redo.begin(), redo.end(), [&](int p, int q) { return netPins[p].size() < netPins[q].size(); });
        for (int k : redo) s.draw(k);
        double c = s.total();
        if (c <= cost || u01() < exp((cost - c) / T)) {
            cost = c;
            if (c < best - 1e-9) keep();
        } else {
            for (int k : redo) s.rip(k);
            for (auto &m : moved) s.put(m.first, -1);
            for (int q = (int) moved.size() - 1; q >= 0; q--) s.at[moved[q].first] = moved[q].second;
            for (auto &m : moved) s.put(m.first, 1);
            for (auto &q : kept) { s.wire[q.k] = q.wire, s.mine[q.k] = q.mine, s.lost[q.k] = q.lost; s.lay(q.k); }
        }
    }
    load();
    drawAll(s, 4, now() + 5);
    squeeze(s);
    fprintf(stderr, "%ld moves, ", tries);
}

int main(int argc, char **argv) {
    rng.seed(argc > 1 ? atoi(argv[1]) : 1);
    double seconds = argc > 2 ? atof(argv[2]) : 10;
    if (argc > 3) wide = atof(argv[3]);
    if (argc > 4) tall = atof(argv[4]);
    int n;
    if (scanf("%d %d %d", &gap_, &n, &nets) != 3) return 1;
    S.resize(n), netPins.resize(nets);
    for (int i = 0; i < n; i++) {
        int ways;
        if (scanf("%d %d", &S[i].type, &ways) != 2) return 1;
        S[i].w.resize(ways);
        for (auto &w : S[i].w) {
            int r, p;
            if (scanf("%d", &r) != 1) return 1;
            w.r.resize(r);
            w.x0 = w.y0 = 1 << 20, w.x1 = w.y1 = -(1 << 20);
            for (auto &q : w.r) {
                if (scanf("%d %d %d %d %d", &q.hard, &q.x0, &q.y0, &q.x1, &q.y1) != 5) return 1;
                w.x0 = min(w.x0, q.x0), w.y0 = min(w.y0, q.y0), w.x1 = max(w.x1, q.x1), w.y1 = max(w.y1, q.y1);
            }
            if (scanf("%d", &p) != 1) return 1;
            w.p.resize(p);
            for (auto &q : w.p) if (scanf("%d %d %d %d", &q.x, &q.y, &q.d, &q.net) != 4) return 1;
            if (scanf("%lf", &w.cost) != 1) return 1;
        }
        for (int p = 0; p < (int) S[i].w[0].p.size(); p++) netPins[S[i].w[0].p[p].net].push_back({i, p});
    }
    vector<At> at(n);
    int lost = 0, twice = 0;
    int side = 10 + 6 * (int) sqrt((double) n);
    for (int i = 0; i < n; i++) at[i] = {0, rnd(side) * 2, rnd(side)};
    now();
    anneal(at, seconds * 0.35);
    Sheet s;
    for (int more = 0;; more++) { // apart, until there is room for every wire; what is too much goes again later
        part(at);
        edges(at);
        part(at);
        open(s, at);
        drawAll(s, 6, now() + seconds * 0.05);
        if (more == 6 || accumulate(s.lost.begin(), s.lost.end(), 0) == 0) break;
        for (auto &a : at) a.x += a.x / 4, a.y += a.y / 4;
    }
    double first = s.total();
    refine(s, max(0.5, seconds - now()));
    for (int k = 0; k < nets; k++) lost += s.lost[k], twice += s.over(k);
    if (twice != 2 * s.crossings) { fprintf(stderr, "%d crossings counted, %d there\n", s.crossings, twice / 2); return 3; }
    fprintf(stderr, "%d crossings, %.0f to %.0f\n", s.crossings, first, s.total());
    if (lost) { fprintf(stderr, "%d pins not reached\n", lost); return 2; }
    printf("C %.1f\n", s.total());
    for (int i = 0; i < n; i++) printf("S %d %d %d %d\n", i, s.at[i].w, s.at[i].x, s.at[i].y);
    for (int k = 0; k < nets; k++) for (int e : s.wire[k]) printf("W %d %d %d %d\n", k, (e >> 1) % s.W, (e >> 1) / s.W, e & 1);
    return 0;
}
