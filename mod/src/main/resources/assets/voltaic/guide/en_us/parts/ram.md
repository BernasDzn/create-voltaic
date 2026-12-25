---
part: RAM
order: 2
summary: 32 kilobytes that you can write and read as often as you like, for as long as there is power.
tags: 62256, memory, ram, sram, static, bytes, storage, computer
see: parts/eprom, parts/processor, parts/register
leads:
  VCC: Supply, 5 V.
  GND: Ground.
  A0: Address: ones. A14 counts 16,384.
  D0: The byte's ones, in and out. D7 counts 128.
  /CE: Low chooses the chip. High, it does nothing.
  /OE: Low lets it put the byte out.
  /WE: Low writes what is on D0 to D7.
---
Fifteen address lines pick one of 32,768 bytes.

| /CE | /WE | /OE |  |
|---|---|---|---|
| 0 | 1 | 0 | the byte comes out on D0 to D7 |
| 0 | 0 | either | D0 to D7 go into the byte |
| 1 | either | either | it has let go of D0 to D7 |

```demo
supply: 5
part: ram 1,0 right
part: R 10,9 right 10k
part: J 13,7 down 2
trace: 0,0 1,0
trace: 0,8 10,8 10,6
trace: 0,6 0,7 9,7 9,6
trace: 0,1 2,1 2,0
trace: 11,9 11,6
trace: 14,8 11,8
trace: 8,6 1,6
trace: 3,0 3,6
trace: 9,0 3,0
trace: 14,6 14,5 8,5 8,6
trace: 14,9 13,9
trace: 13,7 14,7 14,6
trace: 0,9 10,9
pin: VCC 0,0
pin: GND 14,9
pin: OUT 14,8 D0
pin: IN 0,6 A1
pin: IN 0,8 A0
pin: IN 0,9 IN
pin: IN 0,1 /WE
drive: /WE = 5
read: D0 | D0, V
goal: Find a 1 at address 1 while IN is 0 | A0 > 4 and IN < 1 and /WE > 4 and D0 > 4
solve: A0=5 IN=5 wait=.05
solve: /WE=0 wait=.05
solve: /WE=5 wait=.05
solve: IN=0 wait=.05
caption: One bit of it. Set A0 and IN, click /WE down and up again to write, then change A0 and come back: it is still there.
```

## Wiring it

Beside a [processor](guide:parts/processor), R/W goes to **/WE** and **/OE** to ground. **/CE** goes low only while PHI2 is high and the address is one of its own: on the Voltaic-65's memory board two [NAND gates](guide:parts/quad_nand) see to that, from A15 and PHI2. Without PHI2 in it a write would hit a wrong byte while the address is still changing.

Take the power away and it forgets. What it holds then is nothing in particular.
