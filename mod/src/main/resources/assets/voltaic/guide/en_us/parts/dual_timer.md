---
part: DUAL_TIMER
summary: Two timers in one package.
tags: 556, 555, timer, oscillator, blinker, delay, sequence
leads:
  VCC: Supply for both, 3 to 18 V.
  GND: Ground for both.
  1OUT: First timer's output. Its other leads all start with 1.
  2OUT: Second timer's output. Its other leads all start with 2.
  1/RST: Low holds the first timer's output low.
  2/RST: Low holds the second timer's output low.
---
Each half is a complete [timer](guide:parts/timer), with leads of its own but for the supply. They come in handy together: one sets a delay and the other a pulse, or a slow one switches a fast one on and off.

```demo
supply: 9
part: dual_timer 1,3 right
part: R 0,5 down 10k
part: R 1,7 right 100k
part: EL 6,7 right 10u
part: R 1,1 right 10k
part: R 2,2 right 47k
part: C 10,3 down 1u
part: R 8,5 down 470
part: R 9,5 down 470
part: E 8,7 down 2
part: E 9,7 down 1
trace: 9,5 9,4 6,4 6,3
trace: 2,2 2,3
trace: 2,1 2,2
trace: 10,3 7,3
trace: 3,2 7,2 7,3
trace: 3,3 3,2
trace: 5,3 5,6
trace: 8,5 5,5
trace: 2,7 2,6
trace: 6,7 2,7
trace: 6,6 6,7
trace: 9,7 9,6
trace: 0,5 4,5 4,6
trace: 1,3 1,5
trace: 1,1 1,3
trace: 1,0 1,1
trace: 8,7 8,6
trace: 1,7 1,6
trace: 0,6 1,6
trace: 7,7 7,6
trace: 7,9 7,7
trace: 8,8 7,8
trace: 9,8 8,8
trace: 10,4 10,8 9,8
pin: VCC 1,0
pin: GND 7,9
slider: R4.value 10k..220k log = 47k | Second timer's R, Ω
read: E1.glow | Yellow: the slow one
read: E2.glow | Red: the fast one
caption: The first timer's output works the second one's reset, so the red LED flickers in bursts.
```

## Wiring it

As two single ones. Tie the reset of a timer you use to VCC, unless something should be able to stop it, as here.
