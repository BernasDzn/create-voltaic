[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quartz.png" alt="Quartz crystal" width="320" align="right">

**A sliver of quartz that rings at one frequency and holds an oscillator to it.**

A crystal passes one frequency and very little else: its own, the part's value. Put it where an oscillator's feedback has to pass and the oscillator can run nowhere else, however the parts around it drift. A [coil](Tuning-coil) and a capacitor wander by whole kilohertz; a crystal stays within a few hundred [hertz](Glossary#hertz) of its number.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quartz-8.png" alt="A Pierce oscillator at 1 MHz. It is far too fast to draw, but it shows: once it runs, the gate charges itself several volts negative.">

*A Pierce oscillator at 1 MHz. It is far too fast to draw, but it shows: once it runs, the gate charges itself several volts negative.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make it oscillate

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quartz-8-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Between the output and the input of an amplifying stage, with a small capacitor from each side to ground. The board above is the whole recipe: one [JFET](Junction-FET), 22 pF twice and 1 MΩ.

> **Important:** A crystal works at radio frequency, so a board with one runs as a radio board. It is not a [clock](Glossary#clock) for logic chips. For those, use a [timer](Timer-VT555) or the [4060](14-stage-counter-and-oscillator-VT14060), at a few hertz.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quartz-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Nether Quartz, Iron Sheet, Copper Nugget | 2 × Quartz Crystal |

## Used to make

[Television Transmitter](Television-Transmitter)
