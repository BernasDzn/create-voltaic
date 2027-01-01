[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-seven_segment.png" alt="Seven-segment display" width="320" align="right">

**Eight LEDs shaped into a digit and a point.**

Seven bars make every digit, and an eighth LED is the point. Each has its own [anode](Glossary#anode); they share their cathodes at **CC**.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-seven_segment-13.png" alt="Click the inputs to light the bars. Can you write a 7? A 2?">

*Click the inputs to light the bars. Can you write a 7? A 2?*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Show a 7

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-seven_segment-13-b.png" alt="The same circuit, solved">

</details>

## Wiring it

CC to ground and a resistor of about 330 Ω in front of **every** segment. Its value picks the colour: 1 red, 2 yellow, 3 green, 4 blue, 5 white.

You will seldom drive it by hand. The [segment driver](Seven-segment-driver-VT14511) takes a number in binary and works the seven bars.

| Digit | Bars |
|---|---|
| 0 | a b c d e f |
| 1 | b c |
| 2 | a b d e g |
| 3 | a b c d g |
| 4 | b c f g |
| 5 | a c d f g |
| 6 | a c d e f g |
| 7 | a b c |
| 8 | all seven |
| 9 | a b c d f g |

## What kills it

More than about 50 mA in one bar: a segment straight on 5 V without its resistor is gone in a blink.

## Leads

| Lead | What it is for |
|---|---|
| **a** | Top bar. b and c follow down the right, d is the bottom, e and f go up the left. |
| **g** | Middle bar. |
| **DP** | Decimal point. |
| **CC** | Common cathode. The two are one piece of metal; ground either. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-seven_segment-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | 8 × LED, Black Dye | Seven-Segment Display |
