---
title: My board does nothing
group: board
order: 1
icon: circuit_card
summary: From the supply to the last trace, in the order that finds it soonest.
tags: pcb, board, not working, floating, trace, input, chip
see: boards/drafting_table, boards/circuit_board, parts/index
---
1. **Try it in the drafting table.** It runs there as it will in the world. A red note says what stops it. If it works there, the trouble is outside the board.
2. **Look at the posts with goggles.** Is the supply where you think? Is VCC the +?
3. **Join the grounds.** Two boards that talk need a wire between their GNDs as well as the one for the signal.
4. **Is an input left open?** An input that goes nowhere is neither high nor low. Pull it down or up with 10 to 100 kΩ. Tie the inputs of gates you don't use to ground.
5. **Do two traces cross?** Where they cross on one layer they **join**. Use a [jumper](guide:parts/jumper), or the other side.
6. **Are the leads right?** Point at a lead in the drafting table for its name. A transistor turned round is the classic.
7. **Has something burned?** Goggles name it.

**It works, but not always.** A [clock](term:clock) with a slow or bouncing edge counts double: put a [Schmitt trigger](guide:parts/hex_schmitt) before it. Signals from one board to the next take a tick: slow the clock down.

**It came off the line with bad joints.** Then it was filled without solder mask, or with a cold pot. The [test fixture](item:voltaic:test_fixture) finds both.
