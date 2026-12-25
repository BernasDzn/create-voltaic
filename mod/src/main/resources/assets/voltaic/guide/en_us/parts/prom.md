---
part: PROM
order: 7
summary: Sixteen bytes that you write in the drafting table. Set an address, read a byte.
tags: memory, rom, program, lookup, table, hex, computer, chip
leads:
  A0: Address: ones. A1, A2 and A3 count 2, 4 and 8.
  D0: The byte's ones; D1 to D7 count 2, 4, 8, 16, 32, 64 and 128.
  VCC: Supply, 3 to 15 V.
  GND: Ground.
see: bench/rom_editor, builds/voltaic4, parts/seven_segment
---
Inside is a decoder and a grid of transistors, one wherever you wrote a 1. It is a program for a computer, but also any table you like: digits for a display, notes of a tune, steps of a machine.

**Write it** in the drafting table: click the chip with the hand and type the bytes in hex, address 0 first. `3F065B` puts 3F at 0, 06 at 1, 5B at 2. In creative you can change it on a placed board with the [PROM programmer](guide:bench/rom_editor).

```demo
supply: 5
part: PR 0,9 right 3F065B4F666D7D077F6F777C395E7971
part: SS 9,3 right 1
part: R 8,15 right 220
part: R 8,14 right 220
part: R 8,13 right 220
part: R 8,9 right 220
part: R 7,8 right 220
part: R 5,7 up 220
part: R 4,7 up 220
part: J 4,5 right
trace: 0,9 0,8
trace: 0,12 0,14
trace: 1,12 1,14
trace: 2,12 2,14
trace: 3,12 3,14
trace: 4,12 4,15 8,15
trace: 9,15 15,15 15,1 12,1 12,3
trace: 5,12 5,14 8,14
trace: 9,14 14,14 14,3 13,3
trace: 6,12 6,13 8,13
trace: 9,13 12,13 12,8
trace: 7,12 7,11 11,11 11,8
trace: 7,9 8,9
trace: 9,9 10,9 10,8
trace: 6,9 6,8 7,8
trace: 8,8 9,8
trace: 5,9 5,7
trace: 5,6 5,2 10,2 10,3
trace: 4,9 4,7
trace: 4,6 4,5
trace: 6,5 8,5 8,3 9,3
pin: VCC 0,8
pin: GND 9,11
pin: IN 0,14 A0
pin: IN 1,14 A1
pin: IN 2,14 A2
pin: IN 3,14 A3
read: (A0 + A1 * 2 + A2 * 4 + A3 * 8) / 5 | Address
goal: Show address 10 | A0 < 1 and A1 > 4 and A2 < 1 and A3 > 4
solve: A1=5 A3=5 wait=0.2
caption: A table of digits: `3F065B4F666D7D077F6F777C395E7971`. Click the address and the display shows it, up to F for 15.
```
