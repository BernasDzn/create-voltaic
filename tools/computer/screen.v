// The controller of a LED screen: 8 by 8 pixel characters in 16 colours, sent one byte at a time by a slow
// processor. It keeps the characters in a memory of its own (so that they can be read back and moved up), draws each
// from its font into the cells behind the pixels, and has its own oscillator, which only runs while it has work.
//
//   write 0  a character where the next one goes; 8 goes back and wipes, 12 clears the screen, 13 starts a new line,
//            14 makes room: what stands from here to the end of the row moves right, 15 takes this one out
//   write 1  the column of the next character; with bit 7 set it stays there, whatever is written
//   write 2  its row
//   write 3  its colours: the light in the low four bits (blue, green, red, bright), the ground in the high four
//   read 0   the character that stands where the next one goes
//   read 1, 2  column and row, with bit 7 set while a clearing or a scroll is under way
//   read 3   the colours of that character
module screen (
    input             osc,        // the oscillator, while osc_on
    output            osc_on,
    input             phi2,
    input             rw,
    input             sel,
    input      [1:0]  a,
    input      [7:0]  d,
    output     [7:0]  q,
    output            q_on,
    input      [6:0]  last_col,
    input      [5:0]  last_row,
    // the memory of characters {colours, character}, read and written at ta
    output     [12:0] ta,
    output            t_ce,
    output            t_we,
    output     [15:0] ti,
    input      [15:0] to,
    // the pixels are written at the same address from the font, which shows character ti[7:0]
    output            f_ce,
    output            p_we
);
    localparam NEXT = 2'd0, SOURCE = 2'd1, COMPARE = 2'd2, WRITE = 2'd3;
    // ---- the processor's side: what was written last, and that it was
    wire wclk = ~(phi2 & sel & ~rw);
    reg [7:0] data;
    reg [1:0] which;
    reg       asked;
    always @(posedge wclk) begin
        data <= d;
        which <= a;
        asked <= ~asked;
    end
    // ---- the screen's
    reg       done;
    // (kept in two bits as it stands: whatever they come up as when it is switched on is a state it finds its way on from)
    (* fsm_encoding = "none" *) reg [1:0] state;
    reg [6:0] col, c;
    reg [5:0] row, r;
    reg [7:0] colours;
    reg [15:0] held;
    reg       many, up;           // going through many cells: all of them, moving them up a row or not,
    reg       side, room;         // or those of a row, from the right if to make room
    reg       still;
    assign osc_on = asked ^ done;
    wire last_c = c == last_col, last_r = r == last_row;
    wire at_end = col == last_col, at_foot = row == last_row;
    wire cr = data == 8'd13, bs = data == 8'd8, ff = data == 8'd12;
    wire here = c == col;
    wire blank = side ? (room ? here : last_c) : ~up | last_r;
    wire over = side ? (room ? here : last_c) : last_c & last_r;
    wire row_only = data[7:1] == 7'd7;
    // a new line: by a 13, or by a character in the last column
    wire line = state == NEXT ? which == 2'd0 & cr : state == WRITE & ~many & ~bs & at_end & ~still;
    always @(posedge osc) begin
        case (state)
        NEXT: begin
            held <= {colours, bs ? 8'd32 : data};
            if (which == 2'd0) begin
                if (cr) begin
                    if (~at_foot) done <= asked;
                end else if (ff) begin
                    many <= 1; up <= 0; side <= 0; state <= SOURCE;
                    col <= 0; row <= 0;
                end else if (row_only) begin
                    many <= 1; side <= 1; room <= ~data[0]; state <= SOURCE;
                end else begin
                    if (bs & col != 0) col <= col - 7'd1;
                    state <= WRITE;
                end
            end else begin
                if (which == 2'd1) {still, col} <= data;
                if (which == 2'd2) row <= data[5:0];
                if (which == 2'd3) colours <= data;
                done <= asked;
            end
        end
        SOURCE: begin
            held <= blank ? {colours, 8'd32} : to;
            state <= COMPARE;
        end
        COMPARE: state <= to == held ? SOURCE : WRITE;
        WRITE: begin
            state <= many ? SOURCE : NEXT;
            if (~many) begin
                if (~bs & ~at_end & ~still) col <= col + 7'd1;
                if (~(line & at_foot)) done <= asked;
            end
        end
        endcase
        if (many & (state == WRITE | state == COMPARE & to == held)) begin
            // on to the next cell
            c <= last_c & ~side ? 7'd0 : c + (side & room ? 7'h7F : 7'd1);
            if (last_c & ~side) r <= r + 6'd1;
            if (over) begin
                many <= 0;
                state <= NEXT;
                done <= asked;
            end
        end
        if (line) begin
            col <= 0;
            if (at_foot) begin
                many <= 1; up <= 1; side <= 0; state <= SOURCE;
            end else row <= row + 6'd1;
        end
        if (~many) begin
            c <= ~row_only ? 7'd0 : data[0] ? col : last_col;
            r <= row_only ? row : 6'd0;
        end
    end
    assign ta = many ? {state == SOURCE & ~side ? r + 6'd1 : r, state == SOURCE & side ? c + (room ? 7'h7F : 7'd1) : c} : {row, col};
    assign ti = held;
    wire look = phi2 & sel & rw;
    assign t_ce = osc_on ? ~osc & (state == SOURCE & ~blank | state == COMPARE | state == WRITE) : look & a[0] == a[1];
    assign t_we = osc_on & ~osc & state == WRITE;
    assign f_ce = osc_on & state == WRITE;
    assign p_we = t_we;
    assign q = a == 2'd0 ? to[7:0] : a == 2'd1 ? {osc_on, col} : a == 2'd2 ? {osc_on, 1'b0, row} : to[15:8];
    assign q_on = look;
endmodule
