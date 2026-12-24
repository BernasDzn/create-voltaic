---
item: morse_register
items: inked_tape
block: morse_register[facing=south]
group: morse
order: 2
summary: Inks what it hears onto paper tape, so nobody has to sit and listen.
tags: morse, inker, recorder, tape, telegraph
see: radio/tape, radio/receiving
terminals:
  +: The coil: 12 V, 600 Ω.
  -: The coil's return.
---
Load it with [Paper Tape](item:voltaic:paper_tape). Its coil, or a redstone signal, pulls an inked wheel onto the tape. Clockwork starts with the first mark and runs down a few seconds after the last.

Take out the [Inked Morse Tape](item:voltaic:inked_tape) and use it to read the marks. Long ones are dashes, short ones dots. It writes down what came in and doesn't decode it: that part is yours.

To record a station, feed the coil from a **Tone Detector**: its OUT 1 into a transistor or a relay, and that switches 12 V onto the register.

It works on a plain telegraph line too: a battery, a key at one end, this at the other.
