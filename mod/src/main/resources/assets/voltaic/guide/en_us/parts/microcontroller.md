---
part: MICROCONTROLLER
order: 0
summary: A whole small computer in one chip. You write its program, and it does it on your own board.
tags: vt430, microcontroller, arduino, pic, chip, program, code, computer, pins, timer, blink, automatic
see: computers/chip_language, builds/chip_boards, parts/processor, parts/timer
leads:
  VCC: Supply, 3 to 15 V.
  GND: Ground.
  P1: Pin 1. It can also measure volts, with LEVEL(1).
  P2: Pin 2. It can also measure volts.
  P3: Pin 3. It can also measure volts.
  P4: Pin 4. It can also measure volts.
  P5: Pin 5, on or off. So are all from here to P11.
  SPK: The tone of SOUND, for a speaker or headphones.
---
A processor, its program, its memory and its clock, all on one chip. Give it a supply and it starts. No other parts are needed.

```demo
layout: chip/night_light
slider: light 0.1..10k log = 300 | Light, lux
read: E1.glow > 0.1 | Lamp, ?
goal: Make it dark enough | E1.glow > 0.1
solve: light=0.3 wait=10
caption: Its program measures the volts at the photocell twice a second, and lights the lamp when they are low.
```

What would take a [comparator](guide:parts/comparator_dual), a [timer](guide:parts/timer) and a handful of [gates](guide:parts/quad_nand) is a few lines here. And when you change your mind, you change the lines and not the board.

## Putting a program in

1. On the [Drafting Table](item:voltaic:drafting_table), select the chip and press **Program**. On a board that is laid already, right-click the chip with an empty hand.
2. Write, or take one of the **Examples**. What can't be read is underlined, and the line at the bottom says why.
3. **Burn** puts it into the chip, and the chip starts it from the top.

The program stays in the chip without power, and goes along with the board, its saved layout and its copies. The numbers don't: whenever the chip gets its power back, or the world is loaded again, it starts from the top. While the window is open it shows what every number in the chip is, and which line it is at.

What you can write is under [Programming the microcontroller](guide:computers/chip_language). Six boards that are ready to use are under [Boards with a program](guide:builds/chip_boards).

## Wiring it

- **A button** goes from the supply to a pin. A pin that nothing drives reads as off, so no resistor is needed.
- **An LED** goes from a pin to ground, with a resistor: 330 Ω at 5 V, 1 kΩ at 12 V.
- **Something bigger**, a lamp or a motor, needs a [transistor](guide:parts/nmos), a [relay](guide:parts/relay) or a [Darlington array](guide:parts/darlington_array) behind the pin. A pin gives some 20 milliamps.
- **A sensor** and a resistor share the supply between them, and their middle goes to one of P1 to P4.
- **A speaker** goes from SPK to ground, with 10 µF [in series](term:series). Take one of 500 Ω, or an [amplifier](guide:parts/audio_amp).

Whatever comes from other boards may be anything between ground and the chip's own supply, and no more.

## What fits in it

| | |
|---|---|
| Program | 2048 words, some 300 lines |
| Memory | 128 numbers |
| Speed | about 1000 simple lines a second, 75 multiplications or 25 divisions |
| Sound | 20 to 5000 Hz |

It is made of 9000 transistors, and they are solved like all the others. A chip that waits costs the server next to nothing. One that turns round and round as fast as it can costs as much as a big board, so put a `WAIT 1` in a loop that only looks at something.

> [!TIP]
> Its clock is on the chip and not a quartz: count on it to one part in twenty. For a time that has to be right, count the beats of an [Oscillator Counter](guide:parts/oscillator_counter) on a pin.
