---
title: Railway signal link
group: line
order: 2
icon: minecraft:rail
summary: Eight levers in the signal box set eight signals up the line, over two wires.
tags: railway, signal, train, signal box, serial, shift register, levers, remote
see: parts/parallel_load_register, parts/shift_register_8, radio/data
---
```machine
file: link
```

1. Lever down. Every signal shows red, whatever the levers say.
2. Set the eight switches in the signal box. A 1 means the line is clear.
3. **SEND**. After three seconds all eight signals change at once.

The left cabinet is the signal box, the right one stands at the line. Between them go the supply's two wires, a clock and one wire of data.

## Inside

| Board | Does |
|---|---|
| Levers, twice | four switches each |
| Sender | a [parallel-load register](guide:parts/parallel_load_register) takes all eight at once and passes them out one by one; an [oscillator and counter](guide:parts/oscillator_counter) gives eight beats and stops |
| Receiver | a [shift register](guide:parts/shift_register_8) takes them in unseen. When the clock pauses, it shows all eight |
| Signal, eight times | two lamps and a transistor |

The signals change together because the register keeps two rows of eight: one that shifts and one that shows. A train never sees a signal flicker through somebody else's.

To set them further apart, run four wires between the cabinets. A gap of a hundred blocks costs a few tenths of a volt.
