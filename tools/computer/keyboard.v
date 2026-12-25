// The keyboard's encoder. A key puts its code on kd and closes the strobe; keys that are held show on held.
//
//   read 0   the high byte of the count of sixteenths of a second
//   read 1   the last key's code, with bit 7 set if it hadn't been taken, and takes it
//   read 2   sixteenths of a second, counted by a slow oscillator of its own; clears the mark that one has passed
//   read 3   the keys held down: up, down, left, right, space, return, shift, any other
//   write 3  what pulls /IRQ low: bit 0 a key that waits, bit 1 a sixteenth of a second that has passed
module keyboard (
    input             phi2,
    input             res_n,
    input             rw,
    input             sel,
    input      [1:0]  a,
    input      [1:0]  d,
    output     [7:0]  q,
    output            q_on,
    input             kstb,
    input      [6:0]  kd,
    input      [7:0]  held,
    input             beat,
    output            irq,
    output            full        // a key waits
);
    // the end of a bus cycle spent here
    wire over = ~(phi2 & sel);
    reg [6:0] code;
    reg struck, taken;
    always @(posedge kstb) begin
        code <= kd;
        struck <= ~struck;
    end
    reg [15:0] count;
    reg passed;
    always @(posedge beat) begin
        count <= count + 16'd1;
    end
    wire phi1 = ~phi2;
    reg [1:0] told;
    reg want_key, want_beat;
    // (during a reset every end of a cycle counts, so nothing is left waiting)
    wire end_1 = ~(phi2 & (sel & a == 2'd1 | ~res_n));
    wire end_2 = ~(phi2 & (sel & a == 2'd2 & rw | ~res_n));
    wire end_3 = ~(phi2 & (sel & a == 2'd3 & ~rw | ~res_n));
    always @(posedge end_1) taken <= struck;
    always @(posedge end_2) passed <= count[0];
    always @(posedge end_3) {want_beat, want_key} <= d & {2{res_n}};
    wire waits = struck ^ taken, late = count[0] ^ passed;
    assign full = waits;
    assign irq = waits & want_key | late & want_beat;
    assign q = a == 2'd0 ? count[15:8] : a == 2'd2 ? count[7:0] : a == 2'd3 ? held : {waits, code};
    assign q_on = phi2 & sel & rw;
endmodule
