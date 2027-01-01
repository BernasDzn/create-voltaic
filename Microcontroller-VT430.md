[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-microcontroller.png" alt="Microcontroller (VT430)" width="320" align="right">

**A whole small computer in one chip. You write its program, and it does it on your own board.**

A processor, its program, its memory and its clock, all on one chip. Give it a supply and it starts. No other parts are needed.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-microcontroller-19.png" alt="Its program measures the volts at the photocell twice a second, and lights the lamp when they are low.">

*Its program measures the volts at the photocell twice a second, and lights the lamp when they are low.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make it dark enough

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-microcontroller-19-b.png" alt="The same circuit, solved">

</details>

What would take a [comparator](Dual-comparator-VT393), a [timer](Timer-VT555) and a handful of [gates](Quad-NAND-gate-VT4000) is a few lines here. And when you change your mind, you change the lines and not the board.

## Putting a program in

1. On the [Drafting Table](Drafting-Table), select the chip and press **Program**. On a board that is laid already, right-click the chip with an empty hand.
2. Write, or take one of the **Examples**. What can't be read is underlined, and the line at the bottom says why.
3. **Burn** puts it into the chip, and the chip starts it from the top.

The program stays in the chip without power, and goes along with the board, its saved layout and its copies. The numbers don't: whenever the chip gets its power back, or the world is loaded again, it starts from the top. While the window is open it shows what every number in the chip is, and which line it is at.

What you can write is under [Programming the microcontroller](Programming-the-microcontroller). Six boards that are ready to use are under [Boards with a program](Boards-with-a-program).

## Wiring it

- **A button** goes from the supply to a pin. A pin that nothing drives reads as off, so no resistor is needed.
- **An LED** goes from a pin to ground, with a resistor: 330 Ω at 5 V, 1 kΩ at 12 V.
- **Something bigger**, a lamp or a motor, needs a [transistor](N-MOSFET), a [relay](Relay) or a [Darlington array](Darlington-array-VT2003) behind the pin. A pin gives some 20 milliamps.
- **A sensor** and a resistor share the supply between them, and their middle goes to one of P1 to P4.
- **A speaker** goes from SPK to ground, with 10 µF [in series](Glossary#series). Take one of 500 Ω, or an [amplifier](Audio-amplifier-VT386).

Whatever comes from other boards may be anything between ground and the chip's own supply, and no more.

## What fits in it

| | |
|---|---|
| Program | 2048 words, some 300 lines |
| Memory | 128 numbers |
| Speed | about 1000 simple lines a second, 75 multiplications or 25 divisions |
| Sound | 20 to 5000 Hz |

It is made of 9000 transistors, and they are solved like all the others. A chip that waits costs the server next to nothing. One that turns round and round as fast as it can costs as much as a big board, so put a `WAIT 1` in a loop that only looks at something.

> **Tip:** Its clock is on the chip and not a quartz: count on it to one part in twenty. For a time that has to be right, count the beats of an [Oscillator Counter](14-stage-counter-and-oscillator-VT14060) on a pin.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **P1** | Pin 1. It can also measure volts, with LEVEL(1). |
| **P2** | Pin 2. It can also measure volts. |
| **P3** | Pin 3. It can also measure volts. |
| **P4** | Pin 4. It can also measure volts. |
| **P5** | Pin 5, on or off. So are all from here to P11. |
| **SPK** | The tone of SOUND, for a speaker or headphones. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-microcontroller-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | Microcontroller (VT430) |

## See also

| | |
|---|---|
| **[Programming the microcontroller](Programming-the-microcontroller)** | Every word that the small programmable chip knows, with programs to copy. |
| **[Boards with a program](Boards-with-a-program)** | A night light, a crossing, a doorbell, dice and a code lock. One chip each, and a program you can change. |
| **[8-Bit processor (VT65C02)](8-Bit-processor-VT65C02)** | An 8-bit processor with the instructions of the 65C02, the kind that home computers of the eighties had. |
| **[Timer (VT555)](Timer-VT555)** | The timer chip: a resistor and a capacitor set how long, and it blinks, delays or pulses. |
