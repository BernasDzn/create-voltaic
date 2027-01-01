[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-led.png" alt="LED" width="320" align="right">

**Lights when current flows from A to K. Always give it a resistor.**

It takes about 2 V to light (3 V for blue and white) and after that hardly any more, however much current flows. So something else must set the current: a resistor.

**R = (supply − 2 V) / 10 mA.** From 5 V that is 300 Ω; from 12 V, 1 kΩ.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-led-15.png" alt="20 mA is its rating. Click a dead one to replace it.">

*20 mA is its rating. Click a dead one to replace it.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Burn it out

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-led-15-b.png" alt="The same circuit, solved">

</details>

Its value is the colour: 1 red, 2 yellow, 3 green, 4 blue, 5 white.

## What kills it

About two and a half times its 20 mA, for half a second. It fails open and stays dark. Backwards it only stays off.

## Leads

| Lead | What it is for |
|---|---|
| **A** | Anode, towards the +. |
| **K** | Cathode, towards ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-led-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Redstone Dust, Glowstone Dust, Copper Nugget, Glass Pane | 4 × LED |

## Used to make

[LED Pilot Light](LED-Pilot-Light), [Mimic Board](Mimic-Board), Optocoupler, RGB LED, Seven-Segment Display

## See also

| | |
|---|---|
| **[RGB LED](RGB-LED)** | Red, green and blue LEDs under one lens, for any colour you can mix. |
| **[Resistor](Resistor)** | Limits current. The part you will use most. |
| **[Your first circuit board](Your-first-circuit-board)** | An LED, a resistor and four traces. Draw it, make it, lay it down. |
