// VT430: a small processor of 16 bits with all it needs on one chip. One number at a time in A, 128 words of memory, 2048 words
// of program. An instruction takes two beats of its clock: one to fetch it, one to do it (LP: three).
//
//   15..12  what it does     11  0: with the number in 10..0, 1: with the word in memory at 10..0 (see `at`)
//
//   0 LD   A = b             8 ST    memory = A
//   1 ADD  A = A + b, C      9 LP    A = the word of the program at A
//   2 ADC  A = A + b + C, C  A JMP   goes on at b
//   3 SUB  A = A - b, C, L   B CALL  goes on at 10..0, and A = where it would have gone on
//   4 AND                    C JZ    if A is 0 (11: if it isn't)
//   5 OR                     D JC    if C is up (11: if it is down). After SUB it is up if A was no less than b, without signs
//   6 XOR                    E JL    if L is up (11: if it is down): after SUB, if A was less than b, with signs
//   7 SHR  A = A / 2, C      F SLEEP until the next beat (11: until BEATS is UNTIL)
//
//   Where in memory: 0 to 127, or with bit 8, the word that X points at, or with bit 9, one of these:
//   0 PINS   1 OUT   2 DIR (14..11: pins 4 to 1 stand for volts, not for on and off)   3 BEATS   4 UNTIL   5 TIME, BEATS / 4
//   6 TONE   7 VOLTS (written: 3..0 which of pins 4 to 1, 4 starts it; read: how far it has counted, and 15: whether it is done)   8 X
module vt430 (
    input             clk,      // while `awake`
    output            awake,
    input             res_n,
    input             half,     // goes over 64 times a second, whatever else rests
    // the program, and which word of it comes next (for whoever watches it)
    output     [10:0] at,
    output     [10:0] pa,
    output            p_ce,
    input      [15:0] po,
    // the memory
    output     [6:0]  ma,
    output            m_ce,
    output            m_we,
    output     [15:0] mi,
    input      [15:0] mo,
    // the pins
    input      [10:0] pin,
    output reg [10:0] out,
    output reg [10:0] dir,
    output reg [3:0]  volts,
    // a tone and a stopwatch, on a quicker clock that runs while either is at work
    input             osc,
    output            osc_on,
    output            spk,
    output reg [4:0]  meter,    // 3..0 which pin, 4 lets the ramp go
    input             over      // the ramp has come as high as the pin
);
    localparam [1:0] FETCH = 2'b00, DO = 2'b01, LOOK = 2'b11, START = 2'b10;
    reg [1:0]  st;
    reg [15:0] ir, a;
    reg [10:0] pc;
    reg        c, l;
    reg [6:0]  x;
    wire do_it = st == DO;
    wire [3:0] op = ir[15:12];
    wire m = ir[11];

    // ---- where in memory
    wire ld = ~op[3], st_ = op == 4'h8, jmp = op == 4'hA;
    wire uses = m & (ld & op != 4'h7 | jmp) | st_;
    wire io = ir[9];
    assign ma = ir[8] ? x : ir[6:0];
    assign mi = a;
    assign m_ce = do_it & uses & ~io & ~clk;
    assign m_we = m_ce & st_;
    wire put = do_it & st_ & io;
    wire w_out = put & ir[3:0] == 4'd1, w_dir = put & ir[3:0] == 4'd2, w_until = put & ir[3:0] == 4'd4, w_tone = put & ir[3:0] == 4'd6,
         w_meter = put & ir[3:0] == 4'd7, w_x = put & ir[3:0] == 4'd8;

    // ---- what it works with
    // (pins change whenever they like, so nothing but LD should look at them: there each has a bit of A to itself, that takes it
    // as it was or as it is)
    reg [17:0] beats;
    reg [15:0] until;
    reg [9:0]  tone;
    reg [10:0] count;
    wire done;
    reg [15:0] from;
    always @* case (ir[2:0])
        3'd0: from = {5'd0, pin};
        3'd1: from = {5'd0, out};
        3'd2: from = {1'b0, volts, dir};
        3'd3: from = beats[15:0];
        3'd5: from = beats[17:2];
        3'd7: from = {done, 4'd0, count};
        default: from = 16'd0;
    endcase
    wire [15:0] b = m & ~&op[3:2] ? io ? from : mo : {5'd0, ir[10:0]}; // (of JZ, JC and JL it is the other way round)

    // ---- what comes of it
    wire sub = op[1:0] == 2'b11;
    wire adds = do_it & ~|op[3:2]; // (what isn't wanted from it shouldn't keep it busy)
    wire [16:0] sum = {1'b0, a} + {1'b0, (b ^ {16{sub}}) & {16{adds}}} + {16'd0, sub | op[1] & c};
    wire less = a[15] ^ b[15] ? a[15] : sum[15];
    reg [15:0] r;
    always @* casez (op)
        4'b0000: r = b;
        4'b0001, 4'b0010, 4'b0011: r = sum[15:0];
        4'b0100: r = a & b;
        4'b0101: r = a | b;
        4'b0110: r = a ^ b;
        4'b0111: r = {m & a[15], a[15:1]};
        default: r = {5'd0, pc};
    endcase
    wire takes = do_it & (ld | op == 4'hB);
    always @(posedge clk) begin
        if (takes) a <= r;
        else if (st == LOOK) a <= po;
        if (do_it & ld & |op[1:0] & (~op[2] | &op[1:0])) c <= op[2] ? a[0] : sum[16];
        if (do_it & op == 4'h3) l <= less;
        if (w_out) out <= a[10:0];
        if (w_dir | st == START) {volts, dir} <= st == START ? 15'd0 : a[14:0];
        if (w_until) until <= a;
        if (w_tone | st == START) tone <= st == START ? 10'd0 : a[9:0];
        if (w_meter | st == START) meter <= st == START ? 5'd0 : a[4:0];
        if (w_x) x <= a[6:0];
    end

    // ---- where it goes on
    wire goes = op == 4'hC ? (a == 16'd0) ^ m : op == 4'hD ? c ^ m : op == 4'hE ? l ^ m : op == 4'hA | op == 4'hB;
    reg asleep;
    assign at = pc;
    assign pa = st == LOOK ? a[10:0] : pc;
    assign p_ce = (st == FETCH & ~asleep | st == LOOK) & ~clk;
    reg reset;
    always @(posedge clk) begin
        reset <= ~res_n;
        if (reset) st <= START;
        else case (st)
            FETCH: st <= asleep ? FETCH : DO;
            DO: st <= op == 4'h9 ? LOOK : FETCH;
            default: st <= FETCH;
        endcase
        if (st == FETCH & ~asleep) ir <= po;
        if (st == START) pc <= 11'd0;
        else if (st == FETCH & ~asleep) pc <= pc + 11'd1;
        else if (do_it & op[3] & goes) pc <= b[10:0];
    end

    // ---- time, and sleep: its clock then starts for a few beats whenever `half` goes over
    reg h1, h2;
    wire beat = h1 ^ h2;
    wire due = beats[15:0] == until;
    assign awake = ~asleep | half ^ h2 | ~res_n | reset;
    always @(posedge clk) begin
        h1 <= half;
        h2 <= h1;
        if (st == START) asleep <= 1'b0;
        else if (do_it & op == 4'hF) asleep <= 1'b1;
        else if (m ? due : beat) asleep <= 1'b0;
    end

    // ---- the tone: up for half of so many beats of osc, down for the other half
    wire sounds = |tone, runs = meter[4];
    assign osc_on = sounds | runs ^ done | spk;
    reg [8:0] left;
    reg up;
    assign spk = up;
    always @(posedge osc) begin
        if (left == 9'd0) begin
            up <= ~up & sounds;
            left <= tone[9:1] - {8'd0, ~(tone[0] & up)};
        end else left <= left - 9'd1;
    end

    // ---- the stopwatch: it goes on from where it stood, so what it took is what it shows less what it showed before
    reg stop;
    assign done = stop;
    always @(posedge osc) begin
        stop <= over & runs;
        if (runs & ~stop) count[0] <= ~count[0];
    end
    genvar i;
    generate for (i = 1; i < 11; i = i + 1) begin : chain
        always @(negedge count[i - 1]) count[i] <= ~count[i];
    end endgenerate

    // (both are chains in which each flip-flop counts how often the one before falls)
    always @(posedge clk) if (beat) beats[0] <= ~beats[0];
    generate for (i = 1; i < 18; i = i + 1) begin : hours
        always @(negedge beats[i - 1]) beats[i] <= ~beats[i];
    end endgenerate
endmodule
