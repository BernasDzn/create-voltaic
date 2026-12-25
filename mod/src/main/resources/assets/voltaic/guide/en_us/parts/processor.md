---
part: PROCESSOR
order: 1
summary: An 8-bit processor with the instructions of the 65C02, the kind that home computers of the eighties had.
tags: 6502, 65C02, cpu, processor, computer, microprocessor, machine code, assembler, address, data
see: computers/index, computers/own_cards, parts/ram, parts/eprom
leads:
  VCC: Supply, 5 V.
  GND: Ground.
  A0: Address: ones. A15 counts 32,768.
  D0: The byte's ones, in and out. D7 counts 128.
  R/W: High while it reads, low while it writes.
  PHI2: The clock. One cycle on the bus for each beat.
  SYNC: High while it fetches an instruction.
  /IRQ: Low asks it to stop what it does and look. Tie it high through 10 kΩ.
  /NMI: Falling, the same, and it can't refuse. Tie it high through 10 kΩ.
  /RES: Low holds it still. Let go, and it starts from the beginning.
---
It does one thing over and over: put out an **address**, and read or write the byte there. Everything else in a computer is what answers at which address.

```demo
supply: 5
part: processor 0,2 right
part: RN 8,13 left 330
part: E 0,11 down 3
part: E 1,11 down 3
part: E 2,11 down 3
part: E 3,11 down 3
part: E 4,11 down 3
part: E 5,11 down 3
trace: 0,8 0,11
trace: 1,8 1,11
trace: 2,8 2,11
trace: 3,8 3,11
trace: 4,8 4,11
trace: 5,8 5,11
trace: 0,12 0,13
trace: 1,12 1,13
trace: 2,12 2,13
trace: 3,12 3,13
trace: 4,12 4,13
trace: 5,12 5,13
trace: 0,1 1,1 1,2
trace: 0,0 5,0 5,2
trace: 13,0 13,2
trace: 13,1 9,1 9,2
trace: 11,1 11,2
trace: 9,2 7,2 7,3 0,3 0,2
trace: 2,2 2,3
trace: 3,2 3,3
trace: 14,2 14,3 15,3 15,14 8,14 8,13
trace: 12,2 12,3 14,3
trace: 10,2 10,3 12,3
pin: VCC 13,0
pin: GND 15,14
pin: IN 0,0 PHI2
pin: IN 0,1 /RES
pin: OUT 0,10 A0
pin: OUT 1,10 A1
pin: OUT 2,10 A2
pin: OUT 3,10 A3
pin: OUT 4,10 A4
pin: OUT 5,10 A5
clock: PHI2 12
slider: PHI2.frequency 2..40 log = 12 | Clock, Hz
read: (A0 > 2) + (A1 > 2) * 2 + (A2 > 2) * 4 + (A3 > 2) * 8 + (A4 > 2) * 16 + (A5 > 2) * 32 | Address
goal: Let it run | /RES > 4 and A2 > 4
solve: /RES=5 wait=2
caption: The oldest trick to see one alive. The data lines are wired to the byte $EA, "do nothing", so that is what it reads wherever it looks. Click /RES to let it go: the lamps count the addresses up, one for every two beats, A0 on the left.
```

## A cycle

| PHI2 | On the bus |
|---|---|
| low | the address and R/W settle, and nobody drives the data |
| high | whoever lives at that address answers, or takes the byte |
| falls | the byte is taken |

## Starting

When /RES goes high it reads the two bytes at $FFFC and $FFFD and goes on at the address they make. So there has to be memory that never forgets up there: an [EPROM](guide:parts/eprom). /IRQ goes by way of $FFFE, /NMI by way of $FFFA.

It knows all instructions of the 65C02, `STZ`, `BRA`, `PHX`, `WAI` and `STP` among them, but for the four that set and test single bits (`RMB`, `SMB`, `BBR`, `BBS`). `WAI` stops it until an interrupt, and while it waits it costs next to nothing.
