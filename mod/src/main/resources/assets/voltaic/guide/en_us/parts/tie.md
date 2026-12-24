---
part: TIE
order: 4
summary: Joins a hole to the copper plane it passes through.
tags: plane, ground, thermal, multilayer
see: boards/layers, parts/via
---
A plane is a whole layer of copper, and holes go through it in a ring of bare board so they don't touch it. Put a tie on a hole that *should* touch: every ground lead on the ground plane, every supply lead on the supply plane.

It has four thin spokes instead of solid copper, so the lead can still be soldered.
