// A serial port. Bytes go out on tx and come in on rx one bit after another, each bit marked by the line's going over: it does at
// every bit's start, and once more in the middle of a one. So a line that is turned round, a tape that doesn't hold still
// levels, runs an eighth too slow or a quarter too fast, all come out right. Between bytes ones are sent.
//
//   write 0  a byte to send, once the one before has been taken
//   write 1  bit 0 has it listen, bit 1 has it send; while neither is up its oscillator rests
//   read 0   the byte that came in, and takes it
//   read 1   7 a byte came in, 6 one can be written, 5 all that was written is out, 3 there is a signal on rx, 1 and 0 as written
module serial (
    input             osc,        // sixteen times a bit, while osc_on
    output            osc_on,
    input             phi2,
    input             res_n,
    input             rw,
    input             sel,
    input             a,
    input      [7:0]  d,
    output     [7:0]  q,
    output            q_on,
    input             rx,
    output reg        tx
);
    // ---- the processor's side
    wire end_put = ~(phi2 & (sel & ~a & ~rw | ~res_n));
    wire end_set = ~(phi2 & (sel & a & ~rw | ~res_n));
    wire end_take = ~(phi2 & (sel & ~a & rw | ~res_n));
    reg [7:0] hold;
    reg put, got, came, taken;
    reg listen, send;
    always @(posedge end_put) begin
        hold <= d;
        put <= res_n & ~put;
    end
    always @(posedge end_set) {send, listen} <= d[1:0] & {2{res_n}};
    always @(posedge end_take) taken <= came;

    // ---- sending. The line changes as a bit starts and, for a one, half way through it
    reg [3:0] part;
    reg [8:0] out;
    reg [3:0] left;
    reg one, asked;
    wire rest = left == 4'd0;
    // (it goes on until all is at rest, and during a reset, which tidies up)
    assign osc_on = listen | send | tx | put ^ got | ~res_n;
    always @(posedge osc) begin
        asked <= put;
        if (~send) begin
            part <= 4'd0;
            left <= 4'd0;
            one <= 1'b1;
            tx <= 1'b0;
            got <= asked;
        end else begin
            part <= part + 4'd1;
            if (part == 4'd15 | part == 4'd7 & one) tx <= ~tx;
            if (part == 4'd15) begin
                if (~rest) begin
                    one <= out[0];
                    out <= {1'b1, out[8:1]};
                    left <= left - 4'd1;
                end else if (asked ^ got) begin
                    one <= 1'b0;
                    out <= {1'b1, hold};
                    left <= 4'd9;
                    got <= asked;
                end else begin
                    one <= 1'b1;
                end
            end
        end
    end

    // ---- listening. How long since the line went over last says what it was: twice short is a one, once long a nought
    reg r1, r2, half, begun;
    reg [4:0] since;
    reg [3:0] more;
    reg [7:0] in, whole;
    wire over = r1 ^ r2;
    wire wide = since[4] | since[3] & (since[2] | since[1] & since[0]);   // 11 and up
    wire lost = since == 5'd31;
    wire bit_in = over & (wide | half);
    wire value = ~wide;
    always @(posedge osc) begin
        r1 <= rx;
        r2 <= r1;
        since <= over ? 5'd0 : lost ? since : since + 5'd1;
        half <= ~lost & listen & (over ? ~wide & ~half : half);
        if (lost | ~listen) more <= 4'd0;
        else if (bit_in) begin
            if (more == 4'd0) more <= value ? 4'd0 : 4'd9;
            else begin
                more <= more - 4'd1;
                in <= {value, in[7:1]};
                if (more == 4'd1 & value) begin
                    whole <= in;
                    came <= ~came;
                end
            end
        end
    end
    wire waits = came ^ taken, room = ~(put ^ got), send_more = asked ^ got;
    assign q = a ? {waits, room, room & rest & ~send_more, 1'b0, ~lost & listen, 1'b0, send, listen} : whole;
    assign q_on = phi2 & sel & rw;
endmodule
