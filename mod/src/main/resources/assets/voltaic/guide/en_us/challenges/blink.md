---
title: Make it blink
group: think
order: 11
icon: timer_chip
summary: A light that goes on and off, and keeps time.
tags: challenge, blink, flash, oscillator, 555, timer, clock
see: parts/timer, parts/clock, parts/oscillator_counter
---
Something has to fill slowly, tip over, empty, and begin again. Nearly every clock is that: a capacitor, a resistor, and a part that decides.

```challenge
id: blink
```

- Any lamp will do: an LED on a board, or a 120 V lamp that a board switches through a relay.
- Hands off. Whenever a switch, button or knob in the circuit moves, the count starts again.
- From one flash to the next it may take between a third of a second and five seconds.
- The [Timer](guide:parts/timer) needs two resistors and a capacitor. Two transistors that keep switching each other off do it as well.

## ? Show me one that works

```demo
supply: 9
part: timer 4,2 right
part: R 4,0 down 10k
part: R 5,1 right 47k
part: EL 3,4 down 10u
part: C 3,3 left 10n
part: R 6,6 left 470
part: E 4,6 left 1
part: J 8,5 up 5
trace: 5,1 5,2
trace: 4,1 5,1
trace: 3,3 7,3 7,2
trace: 3,4 5,4 5,5
trace: 8,4 5,4
trace: 6,1 8,1 8,4
trace: 6,2 6,1
trace: 6,6 6,5
trace: 3,5 4,5
trace: 3,6 3,5
trace: 2,6 3,6
trace: 2,3 2,6
trace: 4,0 8,0
trace: 8,5 7,5
trace: 3,0 4,0
trace: 4,2 3,2 3,0
trace: 4,6 5,6
pin: VCC 3,0
pin: GND 2,6
slider: R2.value 22k..220k log = 47k | R2, Ω
read: E1.amps | LED, A
plot: E1.amps | LED, A
span: 4
caption: Out for 0.33 s, on for 0.4 s. It runs on 9 or 12 V.
```
