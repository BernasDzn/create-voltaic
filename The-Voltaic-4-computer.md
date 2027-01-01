[Things to build](Things-to-build) › Boards

**Four boards make a four-bit computer that you can program with sixteen bytes.**

Nothing in it is special to the mod. An adder, a few registers and a table of bytes, wired in a ring, and it counts, shows and jumps.

The four boards are among the drafting table's saved layouts, group *Computer*. The program counter and the accumulator have four copper layers: print them in creative, or make them as [layered boards](Layered-boards).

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

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-voltaic4-38.png" alt="Click LDA and it adds one at every tick of the clock. ZERO with it holds it at one.">

*Click LDA and it adds one at every tick of the clock. ZERO with it holds it at one.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Count to 3

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-voltaic4-38-b.png" alt="The same circuit, solved">

</details>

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

> **Important:** Keep the [clock](Glossary#clock) at 2 Hz or slower. A step goes from board to board, and each board hands on its voltages [once a game tick](What-the-mod-works-out).

## Or print it

The whole machine in a copper cabinet with a lamp display comes with the mod's source as Create schematics, `voltaic4_computer.nbt` among them. Put the file in your `schematics` folder. There is also a pair of cabinets that send the count [by radio](A-computer-that-reports-by-radio).

**Large lamps:** the *Relay Driver* board in the same group lets the four outputs switch four relays, and those can switch anything. Give the lamps a supply of their own, not joined to the logic's ground, or every click of a relay disturbs the whole network.

## See also

| | |
|---|---|
| **[16x8 PROM (VT7416)](16x8-PROM-VT7416)** | Sixteen bytes that you write in the drafting table. Set an address, read a byte. |
| **[4-bit register (VT4173)](4-bit-register-VT4173)** | Four bits of memory that take a new value only when told. |
| **[4-bit adder (VT4283)](4-bit-adder-VT4283)** | Adds two four-bit numbers. |
| **[Quad 2-to-1 multiplexer (VT4157)](Quad-2-to-1-multiplexer-VT4157)** | Four two-way switches worked by one signal. |
| **[PROM programmer](PROM-programmer)** | Change a memory chip's program on a board that is already laid. |
| **[A computer that reports by radio](A-computer-that-reports-by-radio)** | The Voltaic-4 sends each number it shows to a cabinet across the valley. |
