// What the ports of a factory's computer have behind them (tools/machines/factory.py), roughly, for writing factory.bas with:
// four cells whose motors start by the notch, a boiler that burns what is ordered for it, belts that take their time and
// breakers that trip. The numbers are from the factory in the game.
struct Plant {
    struct Cell {
        const char *address;
        double rated, still, full;          // the breaker's amperes, those of its motors as they start at the last notch, and at work
        double turns = 0, hot = 0, amps = 0; // how near they are to their speed; how long there were too many amperes, seconds
        bool tripped = false;
        vector<pair<string, double>> goods;
        double doing = 0;
    };
    Cell cells[4] = {{"PRESS", 40, 120, 11}, {"MIXER", 60, 160, 24}, {"CRUSHER", 60, 260, 30}, {"REFINERY", 60, 0, 52}};
    struct Freight { double when; string what, to; int many; };
    vector<Freight> belts;
    double fuel = 0, rpm = 16, field = 0, charge = 50, now = 0;
    bool stalled = false, resets = false;
    int trips = 0;

    void order(const string &what, int many, const string &to) {
        double way = to == "PRESS" ? 6 : to == "MIXER" ? 9 : to == "CRUSHER" ? 12 : to == "REFINERY" ? 15 : 20;
        for (; many > 0; many -= 64) belts.push_back({now + way, what, to, min(many, 64)});
    }

    void home(const string &what, int many) { belts.push_back({now + 15, what, "", many}); }

    static bool starts(const string &s, const char *with) { return s.rfind(with, 0) == 0; }

    /** One turn of a cell's work on its goods, if it can do any. */
    void work(int n) {
        Cell &c = cells[n];
        auto &g = c.goods;
        if (n == 1) {
            pair<string, double> *a = 0, *b = 0;
            for (auto &p : g) (p.first == "COPPER INGOT" ? a : b) = &p;
            if (!a || !b || a->second < 4 || b->second < 4) return;
            a->second -= 4; b->second -= 4;
            home("BRASS INGOT", 8);
        } else {
            g[0].second--;
            string w = g[0].first;
            if (n == 0) home(w.substr(0, w.rfind(' ')) + " SHEET", 1);
            else if (n == 2) home("CRUSHED " + w, 1);
            else home(w.substr(w.rfind(' ') + 1) + " INGOT", 1);
        }
        for (size_t i = 0; i < g.size(); ) if (g[i].second <= 0) g.erase(g.begin() + i); else i++;
    }

    /** A sixteenth of a second. */
    void beat(u8 *in, const u8 *out, vector<pair<string, int>> &stock) {
        const double dt = 1 / 16.0;
        now += dt;
        for (size_t i = 0; i < belts.size(); ) {
            Freight f = belts[i];
            if (f.when > now) { i++; continue; }
            belts.erase(belts.begin() + i);
            if (f.to == "BOILER") fuel += 80 * f.many;
            else if (f.to == "") {
                bool had = false;
                for (auto &s : stock) if (s.first == f.what) s.second += f.many, had = true;
                if (!had) stock.push_back({f.what, f.many});
            }
            for (auto &c : cells) if (f.to == c.address) c.goods.push_back({f.what, (double) f.many});
        }
        fuel = max(0.0, fuel - dt);
        double load = cells[1].amps + cells[2].amps + cells[3].amps;
        stalled = load > 125 || stalled && load > 1;
        rpm += ((fuel <= 0 ? 16 : stalled ? 0 : 128) - rpm) * dt / 3;
        field += (min(1.1, out[9] / 8.0) - field) * dt;
        double steam = max(0.0, rpm / 128 * 132 * sqrt(max(0.0, field)) - load * 0.07), house = 122;
        bool reset = out[15] > 7;
        for (int n = 0; n < 4; n++) {
            Cell &c = cells[n];
            if (reset && !resets) c.tripped = false;
            double notch = out[n], volts = c.tripped || !notch ? 0 : (n ? steam : house) / 120;
            double way = 1 / (0.25 + 3 * (15 - notch) / 15);
            c.amps = volts <= 0 ? 0 : volts * (c.still * (1 - c.turns) * way / 4 + (n == 3 ? c.full * way / 4 * (c.goods.empty() ? 0.02 : 1) : c.goods.empty() ? 3 : c.full));
            c.turns += ((volts > 0.5 ? min(1.0, volts) : 0) - c.turns) * dt / (volts > 0 ? 0.6 / way * 1.5 : 4);
            c.hot = max(0.0, c.hot + (c.amps > c.rated * 1.1 ? dt * (c.amps / c.rated) : -dt));
            if (c.hot > 1.5) { c.tripped = true; trips++; printf("%.0f s: breaker of %s tripped\n", now, c.address); }
            if (c.turns > 0.8 && !c.goods.empty() && (c.doing += dt) > (n == 1 ? 4 : n == 3 ? 2.5 : 0.8)) c.doing = 0, work(n);
            in[4 + n] = c.goods.empty() ? 0 : 15;
        }
        resets = reset;
        if (getenv("PLANT") && fmod(now, 2) < dt) {
            printf("%5.0f s: %3.0f RPM %4.0f V", now, rpm, steam);
            for (int n = 0; n < 4; n++) printf("  %s %d %.0f A%s", cells[n].address, out[n], cells[n].amps, cells[n].goods.empty() ? "" : " *");
            printf("\n");
        }
        double battery = cells[0].amps + 9 + (out[8] ? 5 : 0) - 14;
        charge = min(100.0, max(0.0, charge - battery * dt / 360));
        auto line = [](int n, double v, const char *unit) {
            char t[32];
            snprintf(t, sizeof t, "%.1f %s", v, unit);
            showMeter(n - 1, (int) lround(v), t);
        };
        for (int n = 0; n < 4; n++) line(n + 1, cells[n].amps, "A");
        line(5, house, "V"); line(6, 13, "A"); line(7, battery, "A"); line(8, charge, "%"); line(9, steam, "V");
        line(10, cells[1].amps + cells[2].amps, "A"); line(11, rpm, "RPM"); line(12, 13.2, "V"); line(13, 0.6, "A");
    }
};
