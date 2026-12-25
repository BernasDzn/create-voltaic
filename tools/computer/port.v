// Between a processor and something slow that works at its own time: a memory of 2 KB that both of them read and write. The
// processor sees 64 bytes of it at a time.
//
//   $00 to $3F   the bytes of the page chosen
//   $40 to $7F   written, chooses one of the 32 pages
module port (
    input             phi2,
    input             rw,
    input             sel,
    input      [6:0]  a,
    input      [7:0]  d,
    output     [7:0]  q,
    output            q_on,
    // the memory
    output     [10:0] ma,
    output            m_ce,
    output            m_we,
    output     [7:0]  mi,
    input      [7:0]  mo
);
    reg [4:0] page;
    // the end of a cycle that writes there
    wire over = ~(phi2 & sel & a[6] & ~rw);
    always @(posedge over) page <= d[4:0];
    assign ma = {page, a[5:0]};
    assign m_ce = phi2 & sel & ~a[6];
    assign m_we = m_ce & ~rw;
    assign mi = d;
    assign q = mo;
    assign q_on = phi2 & sel & rw & ~a[6];
endmodule
