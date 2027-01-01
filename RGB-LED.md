[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-rgb_led.png" alt="RGB LED" width="320" align="right">

**Red, green and blue LEDs under one lens, for any colour you can mix.**

Three LEDs so close together that the eye adds them up. Red and green make yellow, all three make white.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-rgb_led-13.png" alt="Each colour has its own resistor. Slide and mix.">

*Each colour has its own resistor. Slide and mix.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Mix a cyan

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-rgb_led-13-b.png" alt="The same circuit, solved">

</details>

## Wiring it

K to ground, and **a resistor for each colour**: 100 to 330 Ω from 5 V. One resistor in the common lead doesn't do, because the red LED needs least voltage and takes all the current.

Red lights from 1.8 V, green and blue need about 3 V, so give red a little more resistance to match.

## What kills it

More than about 50 mA in any one of the three. One burnt LED counts as a burnt part.

## Leads

| Lead | What it is for |
|---|---|
| **R** | Red anode. |
| **K** | The cathode all three share, to ground. |
| **G** | Green anode. |
| **B** | Blue anode. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-rgb_led-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | 3 × LED, White Dye | RGB LED |

## Used to make

[LED Screen](LED-Screen)
