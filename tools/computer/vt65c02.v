// VT65C02: an 8-bit processor that runs the 65C02's instructions. One clock, every register a
// rising-edge flip-flop behind a clock gate, so that a register nobody writes doesn't switch at all.
module vt65c02 (
    input             clk,
    input             res_n,
    input             irq_n,
    input             nmi_n,
    input      [7:0]  di,
    output     [7:0]  dout,
    output     [15:0] ab,
    output            we,     // this cycle writes
    output            sync    // this cycle fetches an instruction
);
    // ---- state ----------------------------------------------------------------------
    localparam [4:0]
        FETCH = 5'b00000, OPER = 5'b00001, HIGH = 5'b00011, MEM = 5'b00010, WRITE = 5'b00110,
        PTRL  = 5'b00111, PTRH = 5'b00101, BRA1 = 5'b00100, BRA2 = 5'b01100,
        PUSHH = 5'b01001, PUSHL = 5'b01011, PUSHP = 5'b01010, VECL = 5'b01110, VECH = 5'b01111,
        PUSH  = 5'b10001, PULL = 5'b10011, PULLP = 5'b10010, PULLL = 5'b10110, PULLH = 5'b10111, STEPPC = 5'b10101,
        TARGET = 5'b11001, WAITI = 5'b11000, STOP = 5'b11010, RESET = 5'b11111;
    reg [4:0] st;
    reg [7:0] ir;
    reg [7:0] a, x, y, s, t, al, ah, pcl, pch;
    reg       carry;          // out of an address's low byte
    reg       fn, fv, fd, fi, fz, fc;
    reg       hw;             // this BRK is an interrupt
    reg [1:0] vec;            // 1 NMI, 2 reset, 3 BRK or IRQ
    reg       nmi_was, nmi_due;
    // these three change whenever they like: one flip-flop makes up its mind about each, before a dozen look at it
    // (while those looked for themselves, an interrupt just as the clock rose now and then left a sleeping processor
    // in a state between two, for good)
    reg       res_l, irq_l, nmi_l;
    always @(posedge clk) {res_l, irq_l, nmi_l} <= {res_n, irq_n, nmi_n};

    wire [15:0] pc = {pch, pcl};
    wire fetch = st == FETCH, oper = st == OPER, high = st == HIGH, mem = st == MEM, write = st == WRITE;
    wire ptrl = st == PTRL, ptrh = st == PTRH, bra1 = st == BRA1, bra2 = st == BRA2;

    // ---- what the instruction is --------------------------------------------------------
    wire [2:0] row = ir[7:5];
    wire [2:0] col = ir[4:2];
    wire [1:0] grp = ir[1:0];

    // addressing
    wire is01 = grp == 2'b01, is10 = grp == 2'b10, is00 = grp == 2'b00;
    wire indzp  = is10 & col == 3'b100;                              // (zp): x2 with x odd
    wire m_indx = is01 & col == 3'b000;
    wire m_indy = is01 & col == 3'b100;
    wire m_ptr  = m_indx | m_indy | indzp;
    wire ldxy   = row == 3'b101 | row == 3'b100;                     // LDX/STX use Y where others use X
    wire useyi  = is10 & ldxy & ir[4] & ir != 8'h9E;                               // zp,Y and abs,Y of LDX and STX
    // (TRB stands where others have an index, and so does STZ of an address)
    wire bare   = ir == 8'h14 | ir == 8'h1C | ir == 8'h9C;
    wire plain  = ~(grp == 2'b11);
    wire m_zp   = (col == 3'b001 | ir == 8'h14) & plain;
    wire m_zpx  = col == 3'b101 & plain & ~bare;
    wire m_abs  = (col == 3'b011 | ir == 8'h1C | ir == 8'h9C) & plain;
    wire m_absx = col == 3'b111 & plain & ~bare;
    wire m_absy = is01 & col == 3'b110;
    wire m_imm  = is01 & col == 3'b010 | is00 & col == 3'b000 & ir[7] & ~bra
                | is10 & col == 3'b000 & (ir == 8'hA2 | ~ir[7] | ir[6] | ir == 8'h82);
    wire jsr = ir == 8'h20, rts = ir == 8'h60, rti = ir == 8'h40, brk = ir == 8'h00;
    wire jmp = ir == 8'h4C, jmpi = ir == 8'h6C, jmpx = ir == 8'h7C;
    wire bra = ir == 8'h80;
    wire branch = is00 & col == 3'b100 | bra;
    wire php = ir == 8'h08, plp = ir == 8'h28, pha = ir == 8'h48, pla = ir == 8'h68;
    wire phy = ir == 8'h5A, ply = ir == 8'h7A, phx = ir == 8'hDA, plx = ir == 8'hFA;
    wire dopush = php | pha | phx | phy, dopull = plp | pla | plx | ply;
    wire wai = ir == 8'hCB, stp = ir == 8'hDB;

    // memory operations
    wire stz = ir == 8'h64 | ir == 8'h74 | ir == 8'h9C | ir == 8'h9E;
    wire sta = is01 & row == 3'b100 & ~ir_89 | ir == 8'h92;
    wire ir_89 = ir == 8'h89;                                        // BIT #
    wire stx = is10 & row == 3'b100 & (m_zp | m_zpx | m_abs);
    wire sty = is00 & row == 3'b100 & (m_zp | m_zpx | m_abs) & ~stz;
    wire store = sta | stx | sty | stz;
    wire tsb = ir == 8'h04 | ir == 8'h0C, trb = ir == 8'h14 | ir == 8'h1C;
    wire shiftm = is10 & ~ir[7] & (m_zp | m_zpx | m_abs | m_absx);
    wire incm = is10 & row == 3'b111 & (m_zp | m_zpx | m_abs | m_absx);
    wire decm = is10 & row == 3'b110 & (m_zp | m_zpx | m_abs | m_absx);
    wire rmw = tsb | trb | shiftm | incm | decm;

    // what is worked out, either from memory (MEM, or OPER with an immediate) or from a register (OPER)
    wire g01 = is01 & ~ir_89 | indzp;
    wire ora = g01 & row == 3'b000, anda = g01 & row == 3'b001, eor = g01 & row == 3'b010, adc = g01 & row == 3'b011;
    wire lda = g01 & row == 3'b101, cmp = g01 & row == 3'b110, sbc = g01 & row == 3'b111;
    wire ldy = is00 & row == 3'b101 & (m_imm | m_zp | m_zpx | m_abs | m_absx);
    wire ldx = is10 & row == 3'b101 & (m_imm | m_zp | m_zpx | m_abs | m_absx);
    wire cpy = ir == 8'hC0 | ir == 8'hC4 | ir == 8'hCC, cpx = ir == 8'hE0 | ir == 8'hE4 | ir == 8'hEC;
    wire bitm = is00 & row == 3'b001 & (m_zp | m_zpx | m_abs | m_absx) | ir_89;
    wire load = lda | ldx | ldy;
    wire compare = cmp | cpx | cpy;
    // one byte, on a register
    wire iny = ir == 8'hC8, inx = ir == 8'hE8, dey = ir == 8'h88, dex = ir == 8'hCA, inca = ir == 8'h1A, deca = ir == 8'h3A;
    wire tax = ir == 8'hAA, tay = ir == 8'hA8, txa = ir == 8'h8A, tya = ir == 8'h98, tsx = ir == 8'hBA, txs = ir == 8'h9A;
    wire shifta = ir == 8'h0A | ir == 8'h2A | ir == 8'h4A | ir == 8'h6A;
    wire clc = ir == 8'h18, sec = ir == 8'h38, cli = ir == 8'h58, sei = ir == 8'h78, clv = ir == 8'hB8, cld = ir == 8'hD8, sed = ir == 8'hF8;
    wire onreg = iny | inx | dey | dex | inca | deca | tax | tay | txa | tya | tsx | txs | shifta;

    // ---- the arithmetic unit ---------------------------------------------------------------
    wire m_mem = m_zp | m_zpx | m_abs | m_absx | m_absy | m_ptr;
    wire work  = (mem & ~store) | (oper & (m_imm & ~stz));           // an operand is on the data bus
    wire wreg  = oper & onreg;
    wire wpull = st == PULL;
    wire dopc  = bra1 | bra2;
    wire stackdown = st == PUSH | st == PUSHH | st == PUSHL | st == PUSHP;
    wire stackup = oper & (dopull | rts | rti) | st == PULLP | st == PULLL;
    wire index = oper & (m_zpx | m_absx | m_absy | m_indx | jmpx) ;
    wire byy = m_absy | useyi;

    wire pA = work & (ora | anda | eor | adc | sbc | cmp | bitm) | wreg & (inca | deca | shifta | tax | tay);
    wire pX = work & cpx | wreg & (inx | dex | txa | txs) | index & ~byy;
    wire pY = work & cpy | wreg & (iny | dey | tya) | index & byy | ptrl & m_indy;
    wire pS = stackdown | stackup | wreg & tsx;
    wire pD = work & (load | rmw) | wpull;
    wire [7:0] p = {8{pA}} & a | {8{pX}} & x | {8{pY}} & y | {8{pS}} & s | {8{pD}} & di | {8{bra1}} & pcl | {8{bra2}} & pch;
    wire subtract = work & (sbc | compare);
    wire qD = work & (ora | anda | eor | adc | bitm) | subtract | index | ptrl & (m_indy);
    wire qA = work & (tsb | trb);
    wire qones = stackdown | wreg & (dex | dey | deca) | work & decm | bra2 & t[7];
    wire [7:0] q = ({8{qD}} & di | {8{qA}} & a | {8{bra1}} & t | {8{qones}}) ^ {8{subtract | work & trb}};
    wire cin = work & (adc | sbc) & fc | work & (compare | incm) | wreg & (inx | iny | inca) | stackup | bra2 & carry;

    wire right = (work & shiftm | wreg & shifta) & ir[6], left = (work & shiftm | wreg & shifta) & ~ir[6];
    wire isand = work & (anda | bitm | trb), isor = work & (ora | tsb), isxor = work & eor;
    wire adds = ~(isand | isor | isxor | right | left);
    wire dec = fd & work & (adc | sbc), decsub = dec & sbc, decadd = dec & adc;

    wire [7:0] pr = p ^ q, ge = p & q;
    wire [8:0] c;
    assign c[0] = cin;
    wire [3:0] low;
    genvar i;
    generate
        for (i = 0; i < 4; i = i + 1) begin : lown
            if (i < 3) assign c[i + 1] = adds & (ge[i] | pr[i] & c[i]);
            assign low[i] = pr[i] ^ c[i];
        end
    endgenerate
    wire half = adds & (ge[3] | pr[3] & c[3]) | decadd & low[3] & (low[2] | low[1]);
    assign c[4] = half;
    wire [3:0] upp;
    generate
        for (i = 4; i < 8; i = i + 1) begin : uppn
            if (i < 7) assign c[i + 1] = adds & (ge[i] | pr[i] & c[i]);
            assign upp[i - 4] = pr[i] ^ c[i];
        end
    endgenerate
    wire bin8 = adds & (ge[7] | pr[7] & c[7]);
    assign c[8] = bin8 | decadd & upp[3] & (upp[2] | upp[1]);
    // decimal: six more where a digit's sum went past nine, ten more (six less) where a digit borrowed
    function [3:0] fix(input [3:0] v, input six, input ten);
        begin
            fix[0] = v[0];
            fix[1] = v[1] ^ (six | ten);
            fix[2] = v[2] ^ (six & ~v[1] | ten & v[1]);
            fix[3] = v[3] ^ (six & (v[1] | v[2]) | ten & ~(v[1] & v[2]));
        end
    endfunction
    wire [7:0] sum = {fix(upp, decadd & c[8], decsub & ~c[8]), fix(low, decadd & half, decsub & ~half)};
    wire rotate = ir[5] & fc;
    wire [7:0] r = {8{isand}} & ge | {8{isor}} & (pr | ge) | {8{adds | isxor}} & sum
        | {8{left}} & {p[6:0], rotate} | {8{right}} & {rotate, p[7:1]};
    wire zero = ~|r;

    // ---- where things go ----------------------------------------------------------------------
    wire irq_due = ~irq_l & ~fi;
    wire int_due = nmi_due | irq_due;
    wire toA = (work & (ora | anda | eor | adc | sbc | lda)) | wreg & (inca | deca | shifta | txa | tya) | wpull & pla;
    wire toX = work & ldx | wreg & (inx | dex | tax | tsx) | wpull & plx;
    wire toY = work & ldy | wreg & (iny | dey | tay) | wpull & ply;
    wire toS = stackdown | stackup | wreg & txs | st == RESET;
    wire toT = work & rmw | ptrl | st == PULLL | st == VECL | oper & branch;
    wire setnz = toA | toX | toY | work & (compare | bitm | rmw);
    wire take = bra | (ir[5] == (ir[7:6] == 2'b00 ? fn : ir[7:6] == 2'b01 ? fv : ir[7:6] == 2'b10 ? fc : fz));
    wire pcinc = fetch & ~(int_due) | oper & (m_imm | m_mem | branch | jmp | jmpi | jmpx | jsr | brk & ~hw)
        | high & ~1'b0 | st == STEPPC;
    wire indirect = jmpi | jmpx;
    wire pcload = st == TARGET | ptrh & indirect | st == PULLH | st == VECH;

    wire [15:0] pcnext = pc + 16'd1;
    wire [8:0] alnext = {1'b0, al} + 9'd1;
    wire toAL = oper & (m_mem | jmp | indirect | jsr) | ptrl | ptrh & ~indirect;
    wire toAH = oper & (m_zp | m_zpx | m_ptr) | high | ptrh & ~indirect | ptrl & indirect & alnext[8];
    wire [7:0] ahin = {8{high | ptrh}} & di | {8{ptrl}} & ah;

    always @(posedge clk) begin
        if (fetch) ir <= di & {8{~int_due}};
        if (fetch) hw <= int_due;
        if (fetch | st == RESET) vec <= st == RESET ? 2'd2 : nmi_due ? 2'd1 : 2'd3;
        if (toA) a <= r;
        if (toX) x <= r;
        if (toY) y <= r;
        if (toS) s <= st == RESET ? 8'hFD : r;
        if (toT) t <= ptrl & m_indy | work ? r : di;
        if (toAL) al <= ptrl ? alnext[7:0] : ptrh ? t : index ? r : di;
        if (toAH) ah <= ahin + {7'd0, carry & (high | ptrh) | ptrl};
        if (oper | ptrl | bra1) carry <= (index & ~(m_zpx | m_indx) | ptrl & m_indy | bra1) & c[8];
        if (pcinc | pcload | bra1)
            pcl <= pcload ? (st == TARGET ? al : t) : bra1 ? r : pcnext[7:0];
        if (pcinc & (&pcl) | pcload | bra2)
            pch <= pcload ? di : bra2 ? r : pcnext[15:8];
        if (setnz & ~(ir_89 | tsb | trb)) fn <= work & bitm ? di[7] : r[7];
        if (setnz) fz <= work & (tsb | trb) ? ~|(di & a) : zero;    // of A AND M, not of what is stored
        if (work & (adc | sbc | bitm & ~ir_89) | oper & clv) fv <= oper & clv ? 1'b0 : bitm ? di[6] : c[7] ^ bin8;
        if (work & (adc | sbc | compare | shiftm) | oper & (shifta | clc | sec))
            fc <= oper & sec | ~(oper & (clc | sec)) & (left ? p[7] : right ? p[0] : c[8]);
        if (oper & (cli | sei) | st == PUSHP) fi <= sei | st == PUSHP;
        if (oper & (cld | sed) | st == PUSHP) fd <= sed & st != PUSHP;
        if (st == PULLP | wpull & plp) {fn, fv, fd, fi, fz, fc} <= {di[7:6], di[3:0]};
        if (st == RESET) {fi, fd} <= 2'b10;
        nmi_was <= ~nmi_l;
        if (~nmi_l & ~nmi_was | st == VECL & vec == 2'd1 | st == RESET) nmi_due <= ~nmi_l & ~nmi_was;
    end

    reg [4:0] nx;
    always @* begin
        case (st)
            FETCH: nx = OPER;
            OPER:
                if (brk) nx = PUSHH;
                else if (jsr) nx = PUSHH;
                else if (dopush) nx = PUSH;
                else if (dopull) nx = PULL;
                else if (rts) nx = PULLL;
                else if (rti) nx = PULLP;
                else if (jmp) nx = TARGET;
                else if (jmpi | jmpx) nx = HIGH;
                else if (branch) nx = take ? BRA1 : FETCH;
                else if (wai) nx = WAITI;
                else if (stp) nx = STOP;
                else if (m_ptr) nx = PTRL;
                else if (m_zp | m_zpx) nx = MEM;
                else if (m_abs | m_absx | m_absy) nx = HIGH;
                else nx = FETCH;
            HIGH: nx = indirect ? PTRL : MEM;
            MEM: nx = rmw ? WRITE : FETCH;
            PTRL: nx = PTRH;
            PTRH: nx = indirect ? FETCH : MEM;
            BRA1: nx = t[7] ^ c[8] ? BRA2 : FETCH;
            PUSHH: nx = PUSHL;
            PUSHL: nx = jsr ? TARGET : PUSHP;
            PUSHP: nx = VECL;
            VECL: nx = VECH;
            PULLP: nx = PULLL;
            PULLL: nx = PULLH;
            PULLH: nx = rti ? FETCH : STEPPC;
            WAITI: nx = ~irq_l | nmi_due ? FETCH : WAITI;
            STOP: nx = STOP;
            RESET: nx = VECL;
            default: nx = FETCH;
        endcase
        if (~res_l) nx = RESET;
    end
    always @(posedge clk) st <= nx;

    // ---- the bus ----------------------------------------------------------------------------------
    wire onstack = st == PUSH | st == PUSHH | st == PUSHL | st == PUSHP | wpull | st == PULLP | st == PULLL | st == PULLH;
    wire onaddr = mem | write | ptrl | ptrh;
    wire onvec = st == VECL | st == VECH;
    wire onpc = ~(onstack | onaddr | onvec);
    assign ab = {16{onpc}} & pc | {16{onaddr}} & {ah, al} | {16{onstack}} & {8'h01, s} | {16{onvec}} & {13'h1FFF, vec, st == VECH};
    assign we = mem & store | write | stackdown;
    assign dout = {8{mem & sta | st == PUSH & pha}} & a | {8{mem & stx | st == PUSH & phx}} & x | {8{mem & sty | st == PUSH & phy}} & y
        | {8{write}} & t | {8{st == PUSHH}} & pch | {8{st == PUSHL}} & pcl
        | {8{st == PUSHP | st == PUSH & php}} & {fn, fv, 1'b1, ~hw, fd, fi, fz, fc};
    assign sync = fetch;
endmodule
