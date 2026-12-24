---
part: DUAL_DECODER_2TO4
summary: Two separate decoders, each turning two bits into one low output out of four.
tags: 4139, 74139, decoder, demultiplexer, address, select
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  1/G: Low switches the first decoder on.
  1A: Counts 1.
  1B: Counts 2.
  1/Y0: Low when the number is 0. 1/Y1 to 1/Y3 follow.
---
| /G | B | A | Low |
|---|---|---|---|
| 0 | 0 | 0 | /Y0 |
| 0 | 0 | 1 | /Y1 |
| 0 | 1 | 0 | /Y2 |
| 0 | 1 | 1 | /Y3 |
| 1 | either | either | none |

```demo
supply: 5
part: dual_decoder_2to4 2,1 right
part: R 5,5 down 330
part: R 6,5 down 330
part: R 7,5 down 330
part: R 8,5 down 330
part: E 5,8 up 3
part: E 6,8 up 3
part: E 7,8 up 3
part: E 8,8 up 3
part: J 1,1 down 5
trace: 6,7 6,6
trace: 8,5 8,4
trace: 6,5 6,4
trace: 0,3 3,3 3,4
trace: 8,7 8,6
trace: 0,1 0,2 4,2 4,4
trace: 5,7 5,6
trace: 5,5 5,4
trace: 7,5 7,4
trace: 7,7 7,6
trace: 0,5 0,4 2,4
trace: 9,8 9,4
trace: 2,0 2,1
trace: 5,8 1,8 1,6
trace: 1,1 2,1
trace: 6,8 5,8
trace: 7,8 6,8
trace: 8,8 7,8
pin: VCC 2,0
pin: GND 9,8
pin: IN 0,1 B
pin: IN 0,3 A
pin: IN 0,5 /G
goal: Light the last one | E4.glow > 0.3
solve: B=5 A=5 wait=.05
caption: Click B and A to choose, and /G to switch the lot off.
```

## Wiring it

As its [bigger brother](guide:parts/decoder_3to8). Use one half to choose between the two others and you have eight outputs.

Tie the enable of a half you don't use to VCC.
