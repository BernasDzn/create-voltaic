---
part: QUARTZ
summary: A sliver of quartz that rings at one frequency and holds an oscillator to it.
tags: crystal, oscillator, resonator, radio, frequency, clock, megahertz
---
A crystal passes one frequency and very little else: its own, the part's value. Put it where an oscillator's feedback has to pass and the oscillator can run nowhere else, however the parts around it drift. A [coil](guide:parts/coil) and a capacitor wander by whole kilohertz; a crystal stays within a few hundred [hertz](term:hertz) of its number.

```demo
supply: 9
part: JF 5,5 right 2
part: R 5,1 down 470
part: QZ 7,3 left 1M
part: S 7,4 down
part: C 3,5 left 22p
part: R 7,6 left 1M
part: C 3,4 left 22p
trace: 6,6 5,6
trace: 2,6 5,6
trace: 2,5 2,6
trace: 2,4 2,5
trace: 7,4 7,3
trace: 3,5 4,5
trace: 7,5 4,5
trace: 7,6 7,5
trace: 8,6 7,6
trace: 5,3 5,4
trace: 5,2 5,3
trace: 3,4 5,4
trace: 5,0 5,1
pin: VCC 5,0
pin: GND 2,6
pin: OUT 8,6 GATE
toggle: S1.set | Connect the crystal
plot: GATE | Gate bias, V
read: supply.amps | Supply current, A
span: 2
goal: Make it oscillate | GATE < -2
solve: S1.set=1 wait=2
caption: A Pierce oscillator at 1 MHz. It is far too fast to draw, but it shows: once it runs, the gate charges itself several volts negative.
```

## Wiring it

Between the output and the input of an amplifying stage, with a small capacitor from each side to ground. The board above is the whole recipe: one [JFET](guide:parts/jfet), 22 pF twice and 1 MΩ.

> [!IMPORTANT]
> A crystal works at radio frequency, so a board with one runs as a radio board. It is not a [clock](term:clock) for logic chips. For those, use a [timer](guide:parts/timer) or the [4060](guide:parts/oscillator_counter), at a few hertz.
