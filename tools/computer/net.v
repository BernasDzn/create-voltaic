// A network port. Two wires go from computer to computer, and one of them at a time says something on them, bit after bit: the line
// goes over as each bit begins, and once more in the middle of a one, so nobody minds which wire is which. A frame is
//
//   ones, a nought, whom it is for (0 for all), whom it is from, what it is, 64 or 256 bytes if it has any, a check of 16 bits, a one
//
// What it is: bits 7 and 6 say 00 "I have it", 01 "take this", 10 "give me that page", 11 "here it is"; bit 5 has it four pages
// long, and not one; bits 4 to 0 are the page asked for. The port answers by itself what is for its station: it takes in what is sent, if there
// is room, and gives out what it is asked for, while the processor does something else.
//
// The processor and the line share a memory of 32 pages of 64 bytes. The line has it while PHI2 is low.
//
//   pages 0 to 3    what came in          4 to 7   what is to go out
//   pages 8 to 11   what was asked for    the rest is the processor's, to be asked for by others
//
//   $00 to $3F   the bytes of the page chosen
//   $40 to $7F   written, chooses the page
//   write $80    whom the next one is for, and bit 7 up if the processor is to be called (irq) when something has come in
//   write $81    what it is: this sends it, once the line has been quiet for a while
//   write $82    what came in has been read, and the next may come
//   read $80     7 something came in, 6 what was to be sent is still on its way, 5 the last one got there, 4 somebody speaks
//   read $81     the station's number
module net (
    input             osc,        // eight times a bit, while osc_on
    output            osc_on,
    input             phi2,
    input             late,       // PHI2, a little later, and later still
    input             later,
    input             res_n,
    input             rw,
    input             sel,
    input      [7:0]  a,
    input      [7:0]  d,
    output     [7:0]  q,
    output            q_on,
    output            irq,
    input      [7:0]  id,
    input             rx,
    output reg        tx,
    output reg        tx_on,
    // the memory
    output     [10:0] ma,
    output            m_ce,
    output            m_we,
    output     [7:0]  mi,
    input      [7:0]  mo
);
    // ---- the processor's side
    wire put = phi2 & sel & ~rw, reset = phi2 & ~res_n;
    wire end_page = ~(put & ~a[7] & a[6]);
    wire end_to = ~(put & a[7] & ~a[1] & ~a[0]);
    wire end_send = ~(put & a[7] & ~a[1] & a[0] | reset);
    wire end_free = ~(put & a[7] & a[1] | reset);
    reg [4:0] page;
    reg [7:0] to, what;
    reg want, taken;
    reg came, got, ok;
    always @(posedge end_page) page <= d[4:0];
    always @(posedge end_to) to <= d;
    always @(posedge end_send) begin
        what <= d;
        want <= res_n & ~want;
    end
    always @(posedge end_free) taken <= came;

    // ---- the memory, by turns
    reg ask, asked, go;           // the line's side wants it: ask goes over, and asked follows once it is done
    reg writes;
    reg [7:0] kept, given;        // what is to be written, what was read
    always @(negedge phi2) go <= ask ^ asked;
    always @(posedge phi2) if (go | ~res_n) begin
        given <= mo;
        asked <= res_n & ~asked;
    end
    wire [10:0] at;
    wire mine_now = phi2 & later & sel & ~a[7] & ~a[6];
    wire line_now = go & ~phi2 & ~later;
    assign ma = late ? {page, a[5:0]} : at;
    assign m_ce = mine_now | line_now;
    assign m_we = mine_now & ~rw | line_now & writes;
    assign mi = late ? d : kept;

    // ---- the line: how long since it went over last
    reg r1, r2;
    reg [12:0] since;
    wire over = r1 ^ r2;
    wire wide = |since[12:3] | since[2] & (since[1] | since[0]);     // five and up
    wire lost = |since[12:4];
    wire quiet = since[12] & since[11];                              // 6144: a sixth of a second

    // ---- one frame, going out or coming in
    localparam REST = 3'd0, HEAD = 3'd1, BODY = 3'd2, SUM = 3'd3, LAST = 3'd4, LEAD = 3'd5;
    reg [2:0] stage;
    reg [2:0] part;               // of a bit
    reg [3:0] count;              // bits
    reg [1:0] head;
    reg [7:0] shift, pos;
    reg [15:0] sum;
    reg one, half;
    reg answers;                  // what goes out is an answer
    reg [7:0] from, kind;         // of what came in last
    reg mine, all, room, free;
    reg reply, waits, wanted;

    wire [7:0] kind_out = answers ? {kind[7], kind[7], kind[5:0]} : what;
    wire large = tx_on & ~answers ? what[5] : kind[5];
    assign at = {tx_on ? answers ? kind[4:2] : 3'd1 : kind[7] ? 3'd2 : 3'd0, (tx_on & answers ? kind[1:0] : 2'd0) | pos[7:6], pos[5:0]};

    wire bit_out = tx_on & part == 3'd7;
    wire value_in = ~wide;
    wire bit_in = ~tx_on & over & (wide | half);
    wire value = tx_on ? shift[0] : value_in;
    wire step = bit_out | bit_in;
    wire counted = stage == HEAD | stage == BODY | stage == SUM & ~tx_on;
    wire carry = sum[15] ^ value;
    wire byte_done = &count[2:0];
    wire [7:0] whole = {value, shift[7:1]};
    wire [7:0] next = pos + 8'd1;
    wire last_out = pos[5:0] == 6'd0 & (~large | pos[7:6] == 2'd0);
    wire last_in = &next[5:0] & (~large | &next[7:6]);
    wire keeps = kind[7] ? kind[6] & mine & waits : (mine | all) & room;

    assign osc_on = ~res_n | ~quiet | rx ^ r1 | want ^ got | tx_on | waits | reply;

    always @(posedge osc) begin
        r1 <= rx;
        r2 <= r1;
        free <= came == taken;
        wanted <= want;
        since <= over | tx_on ? 13'd0 : quiet ? since : since + 13'd1;
        half <= ~lost & ~tx_on & (over ? ~wide & ~half : half);
        part <= tx_on ? part + 3'd1 : 3'd0;
        if (tx_on & (part == 3'd7 | part == 3'd3 & one)) tx <= ~tx;

        if (step & counted) begin
            sum <= {sum[14:0], 1'b0} ^ {3'd0, carry, 6'd0, carry, 4'd0, carry};
            shift <= whole;
        end
        if (step) count <= count + 4'd1;

        if (bit_out) case (stage)
            LEAD: begin
                one <= count != 4'd15;
                if (count == 4'd15) begin
                    stage <= HEAD;
                    head <= 2'd0;
                    shift <= answers ? from : {1'b0, to[6:0]};
                    sum <= 16'hFFFF;
                end
            end
            HEAD: begin
                one <= shift[0];
                if (byte_done) begin
                    head <= head + 2'd1;
                    shift <= head[0] ? kind_out : id;
                    count <= 4'd0;
                    if (head == 2'd1) ask <= ~ask;          // (the first byte there may be)
                    if (head[1]) begin
                        shift <= given;
                        stage <= kind_out[6] ? BODY : SUM;
                        pos <= 8'd1;
                        if (kind_out[6]) ask <= ~ask;
                    end
                end
            end
            BODY: begin
                one <= shift[0];
                if (byte_done) begin
                    shift <= given;
                    count <= 4'd0;
                    if (last_out) stage <= SUM;
                    else begin
                        pos <= next;
                        ask <= ~ask;
                    end
                end
            end
            SUM: begin
                one <= sum[15];
                sum <= {sum[14:0], 1'b0};
                if (count == 4'd15) stage <= LAST;
            end
            default: begin
                one <= 1'b1;
                if (count[0]) begin
                    tx_on <= 1'b0;
                    stage <= REST;
                    if (~answers) begin
                        waits <= to[6:0] != 7'd0;
                        if (to[6:0] == 7'd0) begin
                            got <= wanted;
                            ok <= 1'b1;
                        end
                    end
                end
            end
        endcase

        if (bit_in) case (stage)
            HEAD: if (byte_done) begin
                head <= head + 2'd1;
                count <= 4'd0;
                if (head == 2'd0) begin
                    mine <= whole == id;
                    all <= whole == 8'd0;
                end
                if (head[0]) from <= whole;
                if (head[1]) begin
                    kind <= whole;
                    stage <= whole[6] ? BODY : SUM;
                    pos <= 8'hFF;
                    room <= free;
                    writes <= 1'b1;
                end
            end
            BODY: if (byte_done) begin
                pos <= next;
                kept <= whole;
                count <= 4'd0;
                if (keeps) ask <= ~ask;
                if (last_in) stage <= SUM;
            end
            SUM: if (count == 4'd15) stage <= LAST;
            default: begin                                  // a nought after some ones begins one
                count <= ~value ? 4'd0 : count[2] ? count : count + 4'd1;
                if (~value & count[2]) begin
                    stage <= HEAD;
                    head <= 2'd0;
                    sum <= 16'hFFFF;
                end
            end
        endcase

        if (~tx_on) begin
            if (stage == LAST) begin
                stage <= REST;
                if (sum == 16'd0) begin
                    if (kind[7] == kind[6]) begin           // an answer
                        if (mine & waits) begin
                            waits <= 1'b0;
                            got <= wanted;
                            ok <= 1'b1;
                        end
                    end else if (kind[7]) reply <= mine;
                    else if ((mine | all) & room) begin
                        came <= ~came;
                        reply <= mine;
                    end
                end
            end else if (lost) begin
                stage <= REST;
                count <= 4'd0;
                if (reply | (want & ~got | ~want & got) & wanted == want & quiet & ~waits) begin
                    tx_on <= 1'b1;
                    answers <= reply;
                    reply <= 1'b0;
                    stage <= LEAD;
                    one <= 1'b1;
                    writes <= 1'b0;
                    pos <= 8'd0;
                end else if (waits & quiet) begin
                    waits <= 1'b0;
                    got <= wanted;
                    ok <= 1'b0;
                end
            end
        end
        if (~res_n) begin
            {came, got, ask, tx_on, tx, reply, waits, ok, wanted, answers} <= 10'd0;
            stage <= REST;
            since <= 13'h1800;
        end
    end

    assign q = ~a[7] ? mo : a[0] ? id : {came ^ taken, want ^ got, ok, ~lost, 4'd0};
    assign q_on = phi2 & sel & rw & (a[7] | ~a[6]);
    assign irq = (came ^ taken) & to[7];
endmodule
