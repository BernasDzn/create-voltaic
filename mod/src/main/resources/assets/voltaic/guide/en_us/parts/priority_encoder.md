---
part: PRIORITY_ENCODER
summary: Tells you the number of the highest input that is pulled low.
tags: 4148, 74148, encoder, priority, keyboard, interrupt, buttons
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  /0: Input 0, lowest in rank. Low means "me".
  /7: Input 7, highest in rank.
  /EI: Low switches it on.
  /A0: Counts 1, and is low for a one.
  /A1: Counts 2, low for a one.
  /A2: Counts 4, low for a one.
  /GS: Low while any input is low.
  /EO: Low while none is. To the next chip's /EI.
---
The opposite of a [decoder](guide:parts/decoder_3to8): eight lines in, a number out. If several lines are low at once, the highest wins and the others wait.

Everything on it is upside down. A line speaks by going **low**, and the number comes out with low for one.

```demo
supply: 5
part: priority_encoder 1,1 right
part: R 6,6 down 330
part: R 7,6 down 330
part: R 8,6 down 330
part: R 9,6 down 330
part: E 6,9 up 3
part: E 7,9 up 3
part: E 8,9 up 3
part: E 9,9 up 2
part: J 10,5 left 2
trace: 0,7 3,7 3,4
trace: 9,8 9,7
trace: 7,6 7,4
trace: 9,6 9,2 3,2 3,1
trace: 0,5 2,5 2,4
trace: 8,6 8,5
trace: 10,5 10,1 8,1
trace: 0,3 0,4 1,4
trace: 6,6 6,4
trace: 0,9 4,9 4,4
trace: 6,8 6,7
trace: 5,9 5,4
trace: 8,4 8,3 5,3 5,4
trace: 7,8 7,7
trace: 8,8 8,7
trace: 6,1 7,1
trace: 5,1 6,1
trace: 4,1 5,1
trace: 4,0 4,1
trace: 1,1 1,0 4,0
trace: 9,9 11,9 11,0 7,0 7,1
trace: 8,9 9,9
trace: 7,9 8,9
trace: 6,9 7,9
pin: VCC 4,0
pin: GND 5,9
pin: IN 0,3 /4
pin: IN 0,5 /5
pin: IN 0,7 /6
pin: IN 0,9 /7
drive: /4 = 5
drive: /5 = 5
drive: /6 = 5
drive: /7 = 5
goal: Read out the number 6 | E1.glow > 0.3 and E2.glow > 0.3 and E3.glow < 0.05
solve: /6=0 wait=.05
caption: Click an input to pull it low. The three green LEDs show the number, 4 2 1, and the yellow one says that somebody called.
```

## Wiring it

Eight buttons to ground with a [resistor network](guide:parts/resistor_network) as pull-ups, and you have a keyboard on three wires. Watch **/GS** to know a key is down at all: number 0 and nothing look the same on the other three.

Tie /EI to ground, and the inputs you don't use to VCC.
