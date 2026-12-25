#include "core.cpp"
#include <cstdio>
#include <vector>
#include <cstdlib>
int main(int argc, char** argv) {
    cxxrtl_design::p_vt65c02 d;
    std::vector<unsigned char> m(65536);
    FILE* f = fopen(argv[1], "rb"); size_t got = fread(m.data(), 1, 65536, f); fclose(f); (void) got;
    int start = strtol(argv[2], 0, 16); long max = atol(argv[3]); int ok = strtol(argv[4], 0, 16);
    m[0xfffc] = start & 255; m[0xfffd] = start >> 8;
    d.p_irq__n.set<bool>(true); d.p_nmi__n.set<bool>(true); d.p_res__n.set<bool>(false);
    long ins = 0; int last = -1; int trace = argc > 5 ? atoi(argv[5]) : 0;
    std::vector<int> hist;
    for (long c = 0; c < max; c++) {
        d.p_clk.set<bool>(false); 
        if (c == 5) d.p_res__n.set<bool>(true);
        d.step();
        int ab = d.p_ab.get<unsigned>();
        d.p_di.set<unsigned>(m[ab]); d.step();
        ab = d.p_ab.get<unsigned>();
        bool we = d.p_we.get<bool>();
        if (c > 5 && d.p_sync.get<bool>()) {
            ins++;
            if (trace == 1) printf("%04x %02x a%02x x%02x y%02x s%02x p%d%d%d%d%d%d\n", ab, m[ab], d.p_a.get<unsigned>(), d.p_x.get<unsigned>(), d.p_y.get<unsigned>(), d.p_s.get<unsigned>(), d.p_fn.get<bool>(), d.p_fv.get<bool>(), d.p_fd.get<bool>(), d.p_fi.get<bool>(), d.p_fz.get<bool>(), d.p_fc.get<bool>());
            if (hist.empty() && ins == trace && trace > 1) { printf("after %d instructions %04x a%02x x%02x y%02x s%02x clock %ld\n", trace, ab, d.p_a.get<unsigned>(), d.p_x.get<unsigned>(), d.p_y.get<unsigned>(), d.p_s.get<unsigned>(), c); return 0; } if (ab == last) { printf("%s at %04x after %ld instructions, %ld clocks (%.3f each)\n", ab == ok ? "PASSED" : "trapped", ab, ins, c, double(c) / ins); return ab != ok; }
            last = ab; 
        }
        if (we) m[ab] = d.p_dout.get<unsigned>();
        d.p_clk.set<bool>(true); d.step();
    }
    printf("ran out at %04x after %ld instructions\n", last, ins); return 2;
}
