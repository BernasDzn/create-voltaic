---
part: EPROM
order: 3
summary: 32 kilobytes of program that stay without power. It comes with the Voltaic-65's BASIC in it.
tags: 27256, memory, rom, eprom, program, basic, firmware, computer
see: computers/basic, parts/prom, parts/processor
leads:
  VCC: Supply, 5 V.
  GND: Ground.
  VPP: Only for burning one. Tie it to the supply.
  A0: Address: ones. A14 counts 16,384.
  D0: The byte's ones. D7 counts 128.
  /CE: Low chooses the chip.
  /OE: Low lets it put the byte out.
---
Memory that a computer can start from. Under the little window is the chip itself.

Its text in the drafting table names the program in it. There are six: `BASIC`, everything the [Voltaic-65](guide:ready/voltaic65) knows, with its games, and the same with another program in place of the games, which starts by itself: `FACTORY` for the [Voltaic Works](guide:ready/factory), `OUTPOST` for the [outpost](guide:ready/outpost), and `RELAY` for the [relay](guide:ready/relay65). `TERMINAL` is BASIC that fetches its program over a [cable](guide:computers/network), and `STORE` is the computer that has it there. With no name, or another one, it is erased, and every byte of it is 255. For a table of your own, take the small [PROM](guide:parts/prom) and write its sixteen bytes yourself.

```demo
supply: 5
part: eprom 0,5 right BASIC
part: E 9,4 up 3
part: E 10,4 up 3
part: E 11,4 up 3
part: E 12,4 up 3
part: E 13,4 up 3
part: R 9,2 up 330
part: R 10,2 up 330
part: R 11,2 up 330
part: R 12,2 up 330
part: R 13,2 up 330
part: E 10,12 down 3
part: E 11,12 down 3
part: E 12,12 down 3
part: R 10,14 down 330
part: R 11,14 down 330
part: R 12,14 down 330
trace: 9,5 9,4
trace: 10,5 10,4
trace: 11,5 11,4
trace: 12,5 12,4
trace: 13,5 13,4
trace: 9,3 9,2
trace: 10,3 10,2
trace: 11,3 11,2
trace: 12,3 12,2
trace: 13,3 13,2
trace: 10,11 10,12
trace: 11,11 11,12
trace: 12,11 12,12
trace: 10,13 10,14
trace: 11,13 11,14
trace: 12,13 12,14
trace: 0,4 0,5 0,11 5,11
trace: 0,5 5,5
trace: 5,5 5,4 7,4 7,5
trace: 6,5 6,6 8,6 8,5 8,1 15,1 15,15 10,15
trace: 13,11 13,15
trace: 0,12 6,12 6,11
trace: 0,13 7,13 7,11
trace: 0,14 8,14 8,11
trace: 0,15 9,15 9,11
pin: VCC 0,4
pin: GND 15,15
pin: IN 0,12 A3
pin: IN 0,13 A2
pin: IN 0,14 A1
pin: IN 0,15 A0
read: (A0 + A1 * 2 + A2 * 4 + A3 * 8) / 5 | Address
read: E8.glow > 0.1 | D0, ?
goal: Look at address 13 | A0 > 4 and A1 < 1 and A2 > 4 and A3 > 4
solve: A0=5 A2=5 A3=5 wait=.1
caption: The last sixteen bytes of BASIC, D7 to D3 above and D0 to D2 below. The processor begins by reading addresses 12 and 13 here: 0 and 160, which make $A000. That is where BASIC starts. Where every lamp is lit, nothing was ever written.
```

## Wiring it

**/CE** goes low while the address is one of its own, **/OE** while the [processor](guide:parts/processor) reads. A processor starts from an address at the very top, so this is what belongs up there.
