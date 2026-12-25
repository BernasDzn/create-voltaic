---
title: PROM programmer
group: more
order: 1
icon: prom_chip
summary: Change a memory chip's program on a board that is already laid.
tags: prom, program, hex, bytes, memory
see: parts/prom, builds/voltaic4
---
In creative, **right-click a laid board** that has a PROM on it with an empty hand, anywhere but on its switches and knobs.

- Each row is an address: its byte in hex, then its eight bits. Click a bit to flip it, or drag over several.
- Click a byte to type it. The cursor goes on to the next, so you can type them all in one go.
- The long field at the bottom is the whole program, to paste or to copy out.
- **Write** burns it into the board, which starts again. Its wires stay on. **Revert** goes back to what the board has now.
- A board with several PROMs has a tab for each.
