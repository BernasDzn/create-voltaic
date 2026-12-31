// The Voltaic-65 as a program sees it, for writing its programs with: a 65C02 by its instructions, 32 KB of memory, the
// screen, the keyboard and the wires in and out. The transistors are the solver's business.
//
//   g++ -O2 -std=c++17 -o sim65 sim65.cpp
//   sim65 basic.rom [-c columns] [-r rows] [-n instructions] [-i in] [-m 1] [-w tape] [-l tape] < keys
//
// -u 1 leaves the ports out. With them, what goes out on a channel comes in on it, and there is a little in stock.
// -f 64 has the factory behind them (plant.h), with so much of everything in stock.
// -s writes what the screen shows, a byte a character, then their colours, for picture.py.
// -w keeps what is sent to the tape, -l has it on the tape that is played.
// -a has a second computer with the keys in that file, and a radio card in each; -b loses every so many-th byte on the air;
// -o is another image for the second one.
// -g has the machines of tools/machines/network.py on station 3's links and their amperes on station 2's meter, and one more that takes
// 17 A from that second on, for half a minute.
// -N image:keys:station,... has others on a cable with this one, whose station -y says; keys may be -. A store (store.s) finds a drum,
// which is what the file after -D holds, and which turns -R times a minute. The chips are not here (see check/net.cpp), only what they do.
//
// Keys come from standard input, each once the one before has been taken; what is not a key: \e escape, \b break, \w a second
// without one, \u \d \l \r the arrows, \s prints the screen. It ends when the keys have run out and the processor waits.
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <string>
#include <sys/mman.h>
#include <sys/wait.h>
#include <unistd.h>
#include <sched.h>
#include <vector>
using namespace std;
typedef uint8_t u8;
typedef uint16_t u16;

static u8 mem[65536], chars[64][128], attr[64][128];
static int cols = 48, rows = 32, col, row, colours = 7;
static u8 key, held, inputs, outputs, control;
static u16 beat, beatSeen;
static bool waits, still;
static long long count, limit = 200000000;
static const double PER_BEAT = 6000 / 16.0; // instructions
static u8 A, X, Y, S = 0xFF, P = 0x34;
static u16 PC;
static long long ran[65536];
static bool waiting;
static u8 serial;
static string tapeIn, tapeOut;
static size_t tapeAt;

// ---- the ports (port.v): pages of 64 bytes, and what stands behind them ----
static struct Port { u8 cells[2048], page; } ports[3];
static bool plugged = true;
static vector<pair<string, int>> stock = {{"IRON INGOT", 640}, {"ANDESITE", 100}, {"BRASS SHEET", 7}};
static vector<string> sent;

static string text(const u8 *at) { return string((const char *) at + 1, at[0]); }

static void putText(u8 *at, string t) {
    at[0] = t.size();
    memcpy(at + 1, t.data(), t.size());
}

static void showMeter(int line, int value, string t) {
    u8 *at = ports[0].cells + 64 * line;
    at[0] = value; at[1] = value >> 8;
    putText(at + 2, t);
}

// ---- the radio card (radio65.py): the two computers are two processes, which keep step ----
static struct Station {
    atomic<long long> now, events;
    long long when[65536];
    int what[65536]; // a byte that has gone out, or 256 and 257: the sender went off, and on
} *air;
static int self, losing;
static const long long LATE = 1200, SETTLES = 480, A_BYTE = 120; // instructions
static struct {
    u8 set, sends, in;
    bool came, call, carrier;
    long long last = -1, outAt, onAt, listensAt, taken;
} radio;

static void say(long long at, int what) {
    Station &s = air[self];
    long long n = s.events;
    s.when[n & 65535] = at;
    s.what[n & 65535] = what;
    s.events = n + 1;
}

static void onAir() {
    air[self].now = count;
    Station &o = air[1 - self];
    while (o.now < count - LATE / 2) sched_yield();
    while (radio.taken < o.events && o.when[radio.taken & 65535] + LATE <= count) {
        int w = o.what[radio.taken++ & 65535];
        if (w == 257 && !radio.sends) { radio.call = radio.carrier = true; radio.onAt = count; }
        if (w == 256) radio.carrier = false;
        if (w < 256 && radio.carrier && radio.set & 1 && radio.listensAt < count - A_BYTE && radio.onAt + SETTLES < count - A_BYTE
            && !(losing && rand() % losing == 0)) { radio.in = w; radio.came = true; }
    }
}

static u8 heardOnAir(int r) {
    if (r == 0) { radio.came = false; return radio.in; }
    return radio.set | (radio.came ? 0x80 : 0) | (count >= radio.last ? 0x40 : 0) | (count >= radio.outAt ? 0x20 : 0)
        | (radio.set & 1 && radio.carrier && count > radio.onAt + SETTLES ? 8 : 0);
}

static void toAir(int r, u8 v) {
    if (r == 0) {
        radio.last = max(count, radio.outAt);
        radio.outAt = radio.last + A_BYTE;
        if (radio.sends && radio.set & 2) say(radio.outAt, v);
    } else if (r == 1) {
        if (v & 1 && !(radio.set & 1)) radio.listensAt = count;
        radio.set = v & 3;
    } else {
        radio.call = false;
        if ((v & 1) != radio.sends) say(count, 256 + (radio.sends = v & 1));
        if (radio.sends) radio.carrier = false;
    }
}

// ---- the cable (net.v): each computer is a process, as on the air ----
static const long long FAR = 600, QUIET = 960; // instructions
struct Frame { long long from, until; u8 to, by, kind, data[256]; };
static struct Cable {
    u8 link[16];                        // what the works desk (station 3) has its links at, for -g
    atomic<long long> now[4], events[4];
    atomic<int> over;
    Frame said[4][1024];
} *cable;
static int stations, place;
static struct {
    u8 number, to, what;
    bool came, sends, waits, got, answers;
    u8 back, backTo;
    long long until, taken[4], heard;
} net;
static struct Port netPort, drumPort;
static u8 skin[32768];
static const char *skinFile;
static long long turned;
static int rpm = 64;

static void frame(u8 to, u8 kind, const u8 *data) {
    int bytes = kind & 64 ? kind & 32 ? 256 : 64 : 0;
    Frame &f = cable->said[place][cable->events[place] & 1023];
    f.from = count; f.until = count + (58 + 8 * bytes) * 5 / 4;
    f.to = to; f.by = net.number; f.kind = kind;
    memcpy(f.data, data, bytes);
    net.heard = f.until + FAR;
    cable->events[place]++;
}

static void onCable() {
    cable->now[place] = count;
    for (int j = 0; j < stations; j++) {
        if (j == place) continue;
        while (cable->now[j] < count - FAR / 2 && !cable->over) sched_yield();
        for (long long k = net.taken[j]; k < cable->events[j]; k++) {
            Frame &f = cable->said[j][k & 1023];
            if (f.from + FAR <= count) net.heard = max(net.heard, f.until + FAR);
            if (f.until + FAR > count) break;
            net.taken[j]++;
            bool lost = losing && rand() % losing == 0;
            for (int i = 0; i < stations; i++) {
                for (long long q = max(0LL, cable->events[i] - 8); i != j && q < cable->events[i]; q++) {
                    Frame &o = cable->said[i][q & 1023];
                    lost |= o.from < f.until && f.from < o.until;
                }
            }
            int bytes = f.kind & 32 ? 256 : 64;
            if (lost) continue;
            bool mine = f.to == net.number;
            switch (f.kind >> 6) {
                case 1: if ((mine || !f.to) && !net.came) {
                    memcpy(netPort.cells, f.data, bytes);
                    net.came = true;
                    if (mine) net.answers = true, net.back = f.kind & 63, net.backTo = f.by;
                } break;
                case 2: if (mine) net.answers = true, net.back = f.kind | 64, net.backTo = f.by; break;
                default: if (mine && net.waits) {
                    if (f.kind & 64) memcpy(netPort.cells + 512, f.data, bytes);
                    net.sends = net.waits = false;
                    net.got = true;
                }
            }
        }
    }
    if (net.answers && count > net.heard) {
        net.answers = false;
        frame(net.backTo, net.back, netPort.cells + 64 * (net.back & 31));
    } else if (net.sends && !net.waits && count > net.heard + QUIET) {
        frame(net.to & 127, net.what, netPort.cells + 256);
        if (net.to & 127) net.waits = true; else net.sends = false, net.got = true;
    } else if (net.waits && count > net.heard + QUIET) {
        net.waits = net.sends = net.got = false;
    }
}

static u8 fromCable(int r) {
    if (r & 1) return net.number;
    return (net.came ? 128 : 0) | (net.sends ? 64 : 0) | (net.got ? 32 : 0) | (count < net.heard ? 16 : 0);
}

static void toCable(int r, u8 v) {
    if (r & 2) net.came = false;
    else if (r & 1) net.what = v, net.sends = true, net.got = false;
    else net.to = v;
}

static void drum() {
    u8 *c = drumPort.cells;
    c[5] = rpm; c[6] = 1;
    if (!c[0] || count < turned) return;
    if (rpm < 16) { c[4] = 1; c[0] = 0; return; }
    const long long SECTOR = 22500 / rpm;
    int first = c[1] | c[2] << 8, many = max<int>(1, c[3]);
    if (!turned) { // from the beginning of the next that is the first of them
        long long s = count / SECTOR + 1;
        while (s % 16 != first % 16) s++;
        turned = (s + many) * SECTOR;
        return;
    }
    if (c[0] == 2) memcpy(skin + 64 * first, c + 256, 64 * many); else memcpy(c + 256, skin + 64 * first, 64 * many);
    turned = 0;
    c[4] = c[0] = 0;
}

#include "plant.h"
static Plant *plant;

/** The counter answers at once. */
static void serve() {
    u8 *c = ports[2].cells;
    int many = c[1] | c[2] << 8, answer = 0;
    string thing;
    for (char l : text(c + 64)) if (l != ' ' || !thing.empty() && thing.back() != ' ') thing += l; // (as StockPortBlockEntity.spoken)
    while (!thing.empty() && thing.back() == ' ') thing.pop_back();
    if (c[0] == 3) {
        putText(c + 64, many >= 1 && many <= (int) stock.size() ? stock[many - 1].first : "");
    } else for (auto &s : stock) {
        if (s.first != thing) continue;
        answer = s.second;
        if (c[0] == 2) {
            s.second -= answer = min(answer, many);
            if (plant) plant->order(thing, answer, text(c + 128));
            sent.push_back(to_string(answer) + " " + thing + " TO " + text(c + 128));
        }
    }
    c[1] = answer; c[2] = answer >> 8; c[0] = 0;
}

static Port *port(u16 a) {
    return plugged && a >= 0x9800 && a < 0x9B00 ? &ports[a - 0x9800 >> 8] : cable && a >> 8 == 0x9B ? &netPort
        : skinFile && a >> 8 == 0x9C ? &drumPort : 0;
}

static void show(FILE *f) {
    fprintf(f, "+%s+ %lld instructions\n", string(cols, '-').c_str(), count);
    for (int r = 0; r < rows; r++) {
        string l;
        for (int c = 0; c < cols; c++) {
            u8 k = chars[r][c];
            l += k >= 32 && k < 127 ? string(1, k) : k == 143 ? "#" : k >= 128 ? "%" : " ";
        }
        while (!l.empty() && l.back() == ' ') l.pop_back();
        if (!l.empty()) fprintf(f, "%2d|%s\n", r, l.c_str());
    }
}

static void newline() {
    col = 0;
    if (row < rows - 1) { row++; return; }
    memmove(chars[0], chars[1], 128 * (rows - 1));
    memmove(attr[0], attr[1], 128 * (rows - 1));
    memset(chars[rows - 1], 32, 128);
    memset(attr[rows - 1], colours, 128);
}

static u8 rd(u16 a) {
    if ((a & 0xE000) != 0x8000) return mem[a];
    if (air && a >= 0x9000 && a < 0x9800) return heardOnAir(a & 1);
    if (cable && a >> 8 == 0x9B && a & 128) return fromCable(a & 3);
    if (a >= 0x9000) return port(a) && !(a & 64) ? port(a)->cells[64 * port(a)->page + (a & 63)] : a >> 8;
    int page = a >> 8 & 3, r = a & 3;
    if (page == 0) return r == 0 ? chars[row][col] : r == 1 ? col : r == 2 ? row : attr[row][col];
    if (page == 1) {
        u8 v = (waits ? 0x80 : 0) | key;
        if (r == 0) return beat >> 8;
        if (r == 1) waits = false;
        if (r == 2) { beatSeen = beat; return beat; }
        return r == 3 ? held : v;
    }
    if (page == 3) { // the serial port: what comes in is read from a file, without the time it takes
        bool more = serial & 1 && tapeAt < tapeIn.size();
        return r & 1 ? serial | 0x60 | (more ? 0x88 : 0) : more ? tapeIn[tapeAt++] : 0;
    }
    return inputs;
}

static void wr(u16 a, u8 v) {
    if (a < 0x8000) { mem[a] = v; return; }
    if (a >= 0xA000) { fprintf(stderr, "write of $%02X to $%04X at $%04X\n", v, a, PC); return; }
    if (air && a >= 0x9000 && a < 0x9800) { toAir(a & 3, v); return; }
    if (a >= 0x9000) {
        if (!port(a)) return;
        if (cable && a >> 8 == 0x9B && a & 128) { toCable(a & 3, v); return; }
        Port &p = *port(a);
        if (a & 64) p.page = v & 31;
        else p.cells[64 * p.page + (a & 63)] = v;
        if (a >> 8 == 0x9A && p.cells[0]) serve();
        return;
    }
    int page = a >> 8 & 3, r = a & 3;
    if (page == 0) {
        if (r == 1) { col = v & 127; still = v >> 7; }
        else if (r == 2) row = v & 63;
        else if (r == 3) colours = v;
        else if (v == 13) newline();
        else if (v == 12) { memset(chars, 32, sizeof chars); memset(attr, colours, sizeof attr); col = row = 0; }
        else if (v == 8) { if (col) col--; chars[row][col] = 32; attr[row][col] = colours; }
        else if (v == 14) {
            memmove(chars[row] + col + 1, chars[row] + col, cols - 1 - col);
            memmove(attr[row] + col + 1, attr[row] + col, cols - 1 - col);
            chars[row][col] = 32; attr[row][col] = colours;
        } else if (v == 15) {
            memmove(chars[row] + col, chars[row] + col + 1, cols - 1 - col);
            memmove(attr[row] + col, attr[row] + col + 1, cols - 1 - col);
            chars[row][cols - 1] = 32; attr[row][cols - 1] = colours;
        } else { chars[row][col] = v; attr[row][col] = colours; if (still) return; if (col == cols - 1) newline(); else col++; }
    } else if (page == 1) {
        if (r == 1) waits = false;
        if (r == 3) control = v & 3;
    } else if (page == 2) outputs = v;
    else if (r & 1) serial = v & 3;
    else if (serial & 2) tapeOut += (char) v;
}

static u8 fetch() { return rd(PC++); }
static u16 fetch2() { u16 l = fetch(); return l | fetch() << 8; }
static u16 word(u16 a) { return rd(a) | rd(a + 1) << 8; }
static u16 zword(u8 a) { return mem[a] | mem[(u8) (a + 1)] << 8; }
static void nz(u8 v) { P = (P & ~0x82) | (v & 0x80) | (v ? 0 : 2); }
static void push(u8 v) { mem[0x100 + S--] = v; }
static u8 pull() { return mem[0x100 + ++S]; }
static void compare(u8 r, u8 v) { nz(r - v); P = (P & ~1) | (r >= v); }
static void adc(u8 v) {
    int r = A + v + (P & 1);
    P = (P & ~0x41) | (r > 255) | ((~(A ^ v) & (A ^ r) & 0x80) >> 1);
    A = r;
    nz(A);
}
static void branch(bool yes) { int8_t d = fetch(); if (yes) PC += d; }
static void interrupt(u16 vector) { push(PC >> 8); push(PC); push(P & ~0x10); P = (P | 4) & ~8; PC = word(vector); }

static bool step() {
    count++;
    u8 o = fetch();
    int lo = o & 0x1F;
    auto address = [&](int mode) -> u16 { // by the column of the opcode table
        switch (mode) {
            case 0x01: return zword(fetch() + X);
            case 0x11: return zword(fetch()) + Y;
            case 0x12: return zword(fetch());
            case 0x04: case 0x05: case 0x06: return fetch();
            case 0x14: case 0x15: case 0x16: return (u8) (fetch() + X);
            case 0x0C: case 0x0D: case 0x0E: return fetch2();
            case 0x19: return fetch2() + Y;
            default: return fetch2() + X;
        }
    };
    bool alu = (o & 3) == 1 || (o & 0x1F) == 0x12;
    if (alu && o != 0x89) {
        int what = o >> 5;
        if (what == 4) { wr(address(lo), A); return true; }
        u8 v = lo == 0x09 ? fetch() : rd(address(lo));
        switch (what) {
            case 0: nz(A |= v); break;
            case 1: nz(A &= v); break;
            case 2: nz(A ^= v); break;
            case 3: adc(v); break;
            case 5: nz(A = v); break;
            case 6: compare(A, v); break;
            case 7: adc(~v); break;
        }
        return true;
    }
    auto shift = [&](int what, u8 v) -> u8 {
        int c = P & 1;
        switch (what) {
            case 0: P = (P & ~1) | v >> 7; v <<= 1; break;
            case 1: P = (P & ~1) | v >> 7; v = v << 1 | c; break;
            case 2: P = (P & ~1) | (v & 1); v >>= 1; break;
            default: P = (P & ~1) | (v & 1); v = v >> 1 | c << 7;
        }
        nz(v);
        return v;
    };
    switch (o) {
        case 0x0A: case 0x2A: case 0x4A: case 0x6A: A = shift(o >> 5, A); return true;
        case 0x06: case 0x26: case 0x46: case 0x66: case 0x16: case 0x36: case 0x56: case 0x76:
        case 0x0E: case 0x2E: case 0x4E: case 0x6E: case 0x1E: case 0x3E: case 0x5E: case 0x7E: {
            u16 a = address(lo); wr(a, shift(o >> 5, rd(a))); return true; }
        case 0xE6: case 0xF6: case 0xEE: case 0xFE: { u16 a = address(lo); u8 v = rd(a) + 1; wr(a, v); nz(v); return true; }
        case 0xC6: case 0xD6: case 0xCE: case 0xDE: { u16 a = address(lo); u8 v = rd(a) - 1; wr(a, v); nz(v); return true; }
        case 0x1A: nz(++A); return true;
        case 0x3A: nz(--A); return true;
        case 0x24: case 0x34: case 0x2C: case 0x3C: case 0x89: {
            u8 v = o == 0x89 ? fetch() : rd(address(lo));
            if (o == 0x89) P = (P & ~2) | (A & v ? 0 : 2); else P = (P & ~0xC2) | (v & 0xC0) | (A & v ? 0 : 2);
            return true; }
        case 0x04: case 0x0C: { u16 a = address(lo); u8 v = rd(a); P = (P & ~2) | (A & v ? 0 : 2); wr(a, v | A); return true; }
        case 0x14: { u16 a = fetch(); u8 v = rd(a); P = (P & ~2) | (A & v ? 0 : 2); wr(a, v & ~A); return true; }
        case 0x1C: { u16 a = fetch2(); u8 v = rd(a); P = (P & ~2) | (A & v ? 0 : 2); wr(a, v & ~A); return true; }
        case 0x64: case 0x74: wr(address(lo), 0); return true;
        case 0x9C: wr(fetch2(), 0); return true;
        case 0x9E: wr(fetch2() + X, 0); return true;
        case 0xA2: nz(X = fetch()); return true;
        case 0xA6: nz(X = rd(fetch())); return true;
        case 0xB6: nz(X = rd((u8) (fetch() + Y))); return true;
        case 0xAE: nz(X = rd(fetch2())); return true;
        case 0xBE: nz(X = rd(fetch2() + Y)); return true;
        case 0xA0: nz(Y = fetch()); return true;
        case 0xA4: nz(Y = rd(fetch())); return true;
        case 0xB4: nz(Y = rd((u8) (fetch() + X))); return true;
        case 0xAC: nz(Y = rd(fetch2())); return true;
        case 0xBC: nz(Y = rd(fetch2() + X)); return true;
        case 0x86: wr(fetch(), X); return true;
        case 0x96: wr((u8) (fetch() + Y), X); return true;
        case 0x8E: wr(fetch2(), X); return true;
        case 0x84: wr(fetch(), Y); return true;
        case 0x94: wr((u8) (fetch() + X), Y); return true;
        case 0x8C: wr(fetch2(), Y); return true;
        case 0xE0: compare(X, fetch()); return true;
        case 0xE4: compare(X, rd(fetch())); return true;
        case 0xEC: compare(X, rd(fetch2())); return true;
        case 0xC0: compare(Y, fetch()); return true;
        case 0xC4: compare(Y, rd(fetch())); return true;
        case 0xCC: compare(Y, rd(fetch2())); return true;
        case 0x4C: PC = fetch2(); return true;
        case 0x6C: PC = word(fetch2()); return true;
        case 0x7C: PC = word(fetch2() + X); return true;
        case 0x20: { u16 a = fetch2(); PC--; push(PC >> 8); push(PC); PC = a; return true; }
        case 0x60: PC = pull(); PC |= pull() << 8; PC++; return true;
        case 0x40: P = pull() | 0x30; PC = pull(); PC |= pull() << 8; return true;
        case 0x00: fprintf(stderr, "BRK at $%04X\n", (u16) (PC - 1)); return false;
        case 0x10: branch(!(P & 0x80)); return true;
        case 0x30: branch(P & 0x80); return true;
        case 0x50: branch(!(P & 0x40)); return true;
        case 0x70: branch(P & 0x40); return true;
        case 0x80: branch(true); return true;
        case 0x90: branch(!(P & 1)); return true;
        case 0xB0: branch(P & 1); return true;
        case 0xD0: branch(!(P & 2)); return true;
        case 0xF0: branch(P & 2); return true;
        case 0x08: push(P | 0x30); return true;
        case 0x28: P = pull() | 0x30; return true;
        case 0x48: push(A); return true;
        case 0x68: nz(A = pull()); return true;
        case 0xDA: push(X); return true;
        case 0xFA: nz(X = pull()); return true;
        case 0x5A: push(Y); return true;
        case 0x7A: nz(Y = pull()); return true;
        case 0x18: P &= ~1; return true;
        case 0x38: P |= 1; return true;
        case 0x58: P &= ~4; return true;
        case 0x78: P |= 4; return true;
        case 0xB8: P &= ~0x40; return true;
        case 0xD8: P &= ~8; return true;
        case 0xF8: P |= 8; fprintf(stderr, "SED at $%04X\n", (u16) (PC - 1)); return true;
        case 0x8A: nz(A = X); return true;
        case 0x98: nz(A = Y); return true;
        case 0xAA: nz(X = A); return true;
        case 0xA8: nz(Y = A); return true;
        case 0xBA: nz(X = S); return true;
        case 0x9A: S = X; return true;
        case 0xE8: nz(++X); return true;
        case 0xCA: nz(--X); return true;
        case 0xC8: nz(++Y); return true;
        case 0x88: nz(--Y); return true;
        case 0xEA: return true;
        case 0xCB: waiting = true; return true;
        default: fprintf(stderr, "opcode $%02X at $%04X\n", o, (u16) (PC - 1)); return false;
    }
}

int main(int n, char **a) {
    const char *profile = 0, *dump = 0, *picture = 0, *save = 0, *other = 0, *image = a[1], *drumFile = 0;
    string others;
    net.number = 2;
    bool trace = false, measure = false;
    double kettle = 0;
    long long done = 0, since = 0; // instructions in all, and up to the last RETURN
    for (int i = 2; i + 1 < n; i += 2) {
        long long v = strtoll(a[i + 1], 0, 0);
        switch (a[i][1]) {
            case 'c': cols = v; break;
            case 'r': rows = v; break;
            case 'n': limit = v; break;
            case 'i': inputs = v; break;
            case 't': trace = v; break;
            case 'm': measure = v; break;
            case 'u': plugged = !v; break;
            case 'f': plant = new Plant; stock = {{"RAW IRON", v}, {"RAW COPPER", v}, {"RAW ZINC", v}, {"CHARCOAL", v}}; break;
            case 's': picture = a[i + 1]; break;
            case 'p': profile = a[i + 1]; break;
            case 'd': dump = a[i + 1]; break;
            case 'w': save = a[i + 1]; break;
            case 'a': other = a[i + 1]; break;
            case 'b': losing = v; break;
            case 'o': image = a[i + 1]; break;
            case 'N': others = a[i + 1]; break;
            case 'y': net.number = v; break;
            case 'R': rpm = v; break;
            case 'g': kettle = v; break;
            case 'D': drumFile = a[i + 1]; break;
            case 'l': {
                FILE *t = fopen(a[i + 1], "rb");
                for (int c; t && (c = fgetc(t)) != EOF; ) tapeIn += (char) c;
                if (t) fclose(t);
                break; }
            default: ;
        }
    }
    string keys;
    if (other) {
        air = (Station *) mmap(0, 2 * sizeof(Station), PROT_READ | PROT_WRITE, MAP_SHARED | MAP_ANONYMOUS, -1, 0);
        if (!fork()) self = 1;
    }
    string mine;
    if (!others.empty()) {
        cable = (Cable *) mmap(0, sizeof(Cable), PROT_READ | PROT_WRITE, MAP_SHARED | MAP_ANONYMOUS, -1, 0);
        stations = 2;
        for (char c : others) stations += c == ',';
        for (int k = 1; k < stations && !place; k++) {
            string o = others.substr(0, others.find(','));
            others.erase(0, o.size() + 1);
            if (fork()) continue;
            place = k;
            mine = o.substr(0, o.find(':'));
            image = strdup(mine.c_str());
            o.erase(0, mine.size() + 1);
            mine = o.substr(0, o.find(':'));
            net.number = atoi(o.c_str() + mine.size() + 1);
        }
        FILE *d = drumFile && string(image).find("store") != string::npos ? fopen(skinFile = drumFile, "rb") : 0;
        if (d) { if (!fread(skin, 1, sizeof skin, d)) return 1; fclose(d); }
    }
    FILE *f = fopen(self || !other ? image : a[1], "rb");
    if (!f || !fread(mem + 0x8000, 1, 32768, f)) return 1;
    FILE *typed = self ? fopen(other, "rb") : place ? fopen(mine == "-" ? "/dev/null" : mine.c_str(), "rb") : stdin;
    for (int c; (c = fgetc(typed)) != EOF; ) keys += (char) c;
    srand(1 + self + place);
    for (int i = 0; i < 0x8000; i++) mem[i] = rand();
    for (int i = 0; i < 0x2000; i++) mem[i + 0x8000] = 0xFF;
    memset(chars, 'x', sizeof chars);
    PC = word(0xFFFC);
    showMeter(0, 118, "118.4 V");
    showMeter(1, -2400, "-2.4 kW");
    size_t k = 0;
    double next = PER_BEAT;
    long long quiet = 0, start = 0; // beats without a key since, and when the last one came
    while (count < limit) {
        if (count >= next) {
            beat++;
            next += PER_BEAT;
            if (plant) plant->beat(ports[1].cells, ports[1].cells + 16, stock);
            else memcpy(ports[1].cells, ports[1].cells + 16, 16);
            if (kettle && net.number == 3) memcpy(cable->link, ports[1].cells + 16, 16);
            if (kettle && net.number == 2) {
                static const double DRAWS[] = {3.3, 2.5, 2.5, 16.7};
                double amps = 1.5, now = beat / 16.0;
                for (int i = 0; i < 4; i++) amps += cable->link[i] ? DRAWS[i] : 0;
                if (now > kettle && now < kettle + 30) amps += 16.7;
                char t[2][20];
                snprintf(t[0], 20, "%.1f V", 124 - amps / 4);
                snprintf(t[1], 20, "%.1f A", amps / 2);
                showMeter(0, 124 - amps / 4, t[0]);
                showMeter(1, amps / 2, t[1]);
                showMeter(2, amps / 2, t[1]);
            }
        }
        if (air) onAir();
        if (cable) {
            onCable();
            if (skinFile) drum();
            if (place && cable->over) break;
        }
        bool irq = waits && control & 1 || beat != beatSeen && control & 2 || radio.call || net.came && net.to & 128;
        if (waiting) {
            if (!irq && (air || cable)) {
                count++; // (the other one goes on)
                if (cable && !place && k >= keys.size() && !waits && count - start > 40000 && !kettle) break;
            } else if (!irq) {
                if (control & 2) { count = (long long) next; quiet++; if (k >= keys.size() && !waits && quiet > 80 && !kettle) break; }
                else if (k >= keys.size()) break;
                else count += 100;
            } else waiting = false;
        }
        if (!waiting) {
            if (trace) fprintf(stderr, "%04X A%02X X%02X Y%02X S%02X P%02X %02X\n", PC, A, X, Y, S, P, mem[PC]);
            if (irq && !(P & 4)) interrupt(0xFFFE);
            done++;
            ran[PC]++;
            if (!step()) break;
            if (waiting && since && control & 1) {
                if (measure) fprintf(stderr, "%lld instructions\n", done - since);
                since = 0;
            }
        }
        if (!waits && k < keys.size() && count - start > 300) {
            u8 c = keys[k++];
            quiet = 0;
            if (c == '\\' && k < keys.size()) {
                c = keys[k++];
                if (c == 's') { show(stdout); continue; }
                if (c == 'w') { start = count + 6000; held = 0; continue; }
                if (c == 'b') { waiting = false; interrupt(0xFFFA); start = count + 3000; continue; }
                c = c == 'e' ? 27 : c == 'u' ? 28 : c == 'd' ? 29 : c == 'l' ? 30 : c == 'r' ? 31 : c == 'h' ? 8 : c;
            }
            else if (isalpha(c)) c ^= 32; // (letters come as capitals without SHIFT)
            key = (c == '\n' ? 13 : c) & 127;
            waits = true;
            start = count;
            held = key >= 28 && key < 32 ? 1 << key - 28 : key == 32 ? 16 : key == 13 ? 32 : 128; // until the next one
            if (key == 13) since = done;
        }
    }
    if (save) {
        FILE *t = fopen(save, "wb");
        fwrite(tapeOut.data(), 1, tapeOut.size(), t);
        fclose(t);
    }
    if (picture && !place) {
        FILE *t = fopen(picture, "wb");
        for (int r = 0; r < rows; r++) fwrite(chars[r], 1, cols, t);
        for (int r = 0; r < rows; r++) fwrite(attr[r], 1, cols, t);
        fclose(t);
    }
    if (dump && !place) {
        FILE *d = fopen(dump, "wb");
        fwrite(mem, 1, 32768, d);
        fclose(d);
    }
    if (profile && !place) {
        FILE *p = fopen(profile, "w");
        for (int i = 0; i < 65536; i++) if (ran[i]) fprintf(p, "%04X %lld\n", i, ran[i]);
        fclose(p);
    }
    if (cable) {
        cable->now[place] = 1LL << 60;
        if (!place) {
            cable->over = 1;
            while (wait(0) > 0) ;
        }
        if (skinFile) {
            FILE *d = fopen(skinFile, "wb");
            fwrite(skin, 1, sizeof skin, d);
            fclose(d);
        }
    }
    if (air) {
        air[self].now = 1LL << 60;
        if (!self) wait(0); // (the other one's screen first)
    }
    show(stdout);
    for (auto &l : sent) printf("sent %s\n", l.c_str());
    printf("outputs $%02X\n", outputs);
    return count >= limit;
}
