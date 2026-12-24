---
title: What the mod works out
group: sim
order: 1
icon: oscilloscope
summary: How the simulation runs, and what that means for what you build.
tags: solver, tick, speed, performance, lag, chunk, waveform, real time
see: fix/slow, boards/circuit_board
---
Nothing has a fixed number for how bright, how fast or how hot. Every wire, coil, transistor and valve follows the equations of the real thing, and what you see comes out of that. So circuits from a textbook work here, and so do the mistakes in them.

- **Waveforms are real.** AC is worked out as a swing, at least 48 points for each. Chips are worked out transistor by transistor.
- **Every board is a circuit of its own.** Between boards, and between a board and the wires in the world, voltages are handed over once a game tick, twenty times a second. Inside a board, things can happen a million times faster.
- So a signal takes **two ticks from board to board**, a tenth of a second. A [clock](term:clock) from board to board should stay at a couple of [hertz](term:hertz); put what must be quick on one board.
- **A quiet circuit costs next to nothing.** What changes fast costs most: high frequencies, sparks, motors on AC.
- **A circuit runs while any of its blocks is loaded** and stands still when the last one unloads. Batteries keep their charge, hot things their heat.

If the server can't keep up, a circuit slows down rather than going wrong. Goggles say so. See [It runs slowly](guide:fix/slow).
