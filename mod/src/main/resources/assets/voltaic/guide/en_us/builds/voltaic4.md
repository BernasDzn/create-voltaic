---
title: The Voltaic-4 computer
group: boards
order: 2
icon: prom_chip
summary: Four boards make a four-bit computer that you can program with sixteen bytes.
tags: computer, cpu, program, register, adder, prom, instruction, binary, schematic
see: parts/prom, parts/register, parts/adder, parts/mux, bench/rom_editor, builds/computer_by_radio
---
Nothing in it is special to the mod. An adder, a few registers and a table of bytes, wired in a ring, and it counts, shows and jumps.

The four boards are among the drafting table's saved layouts, group *Computer*. The program counter and the accumulator have four copper layers: print them in creative, or make them as [layered boards](guide:boards/layered).

| Board | Inside | It does |
|---|---|---|
| Program Counter | adder, mux, register | says which step we are at |
| Program Memory | PROM | holds the program: a byte for each step |
| Accumulator | mux, adder, register | holds the number, and adds to it |
| Output | register, four LEDs | shows it |

## The language

Each byte is one step. The first hex digit says what to do, the second is a number.

| Bit | Name | Meaning |
|---|---|---|
| 8_ | JMP | go to the step with this number instead of the next |
| 4_ | LDA | add this number to A |
| 2_ | ZERO | with LDA: forget A first |
| 1_ | OUT | show A |

They add up: `6` is LDA and ZERO, so `60` puts 0 into A. `43` adds 3. `10` shows A. `81` jumps to step 1. `C3` adds 3 **and** jumps to 3.

`6010C1` counts: set zero, show it, add one and go back to the showing. `60104381` counts in threes.

## The accumulator

```demo
layout: computer/accumulator
clock: CLK 1
slider: IMM0 0..5 = 5 | IMM0, V
read: (A0 + A1 * 2 + A2 * 4 + A3 * 8) / 5 | A
goal: Count to 3 | A0 > 4 and A1 > 4 and A2 < 1 and A3 < 1
solve: LDA=5 IMM0=5 wait=3
caption: Click LDA and it adds one at every tick of the clock. ZERO with it holds it at one.
```

## Wire it

Light wire everywhere. Hold a spool to see each pin's name.

1. **5 V** to every VCC, its − to every GND.
2. **A clock** of 2 Hz, 0 to 5 V: a function generator on *square*, amplitude 2.5 V, offset 2.5 V. To CLK on the counter, the accumulator and the output board.
3. **A clear line** with a lever, 5 V while it is on, to CLR on the same three.
4. Memory **D0 to D3** to IMM0 to IMM3 of the counter **and** of the accumulator.
5. Memory **D7** to the counter's JMP. **D6** and **D5** to the accumulator's LDA and ZERO. **D4** to the output board's OUTEN.
6. Counter **PC0 to PC3** to the memory's A0 to A3.
7. Accumulator **A0 to A3** to the output board's A0 to A3.

Lever off, and it runs. Lever on and off starts it again.

> [!IMPORTANT]
> Keep the [clock](term:clock) at 2 Hz or slower. A step goes from board to board, and each board hands on its voltages [once a game tick](guide:principles/simulation).

## Or print it

The whole machine in a copper cabinet with a lamp display comes with the mod's source as Create schematics, `voltaic4_computer.nbt` among them. Put the file in your `schematics` folder. There is also a pair of cabinets that send the count [by radio](guide:builds/computer_by_radio).

**Large lamps:** the *Relay Driver* board in the same group lets the four outputs switch four relays, and those can switch anything. Give the lamps a supply of their own, not joined to the logic's ground, or every click of a relay disturbs the whole network.
