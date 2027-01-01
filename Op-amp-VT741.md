[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp_single.png" alt="Op-amp (VT741)" width="320" align="right">

**The classic op-amp, for a split supply, with leads to trim its offset.**

It amplifies the difference between its inputs some hundred thousand times. Feed part of the output back to **IN-** and it settles where the two inputs are equal, so the resistors alone decide the [gain](Glossary#gain).

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp_single-17.png" alt="Gain is 1 + R2 / R1, with 10 kΩ for R1. The output stops about a volt short of the supplies, at +12 V and -12 V.">

*Gain is 1 + R2 / R1, with 10 kΩ for R1. The output stops about a volt short of the supplies, at +12 V and -12 V.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make a gain of 3

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp_single-17-b.png" alt="The same circuit, solved">

</details>

## Wiring it

It is made for **two supplies**, one above and one below ground, and its output can't reach within a volt or so of either. On one supply, use the [358](Dual-op-amp-VT358) or the [324](Quad-op-amp-VT324), which work down to ground.

> **Tip:** An op-amp with no feedback is a comparator, and a slow one. Use a real [comparator](Dual-comparator-VT393).

## Good to know

Its output moves half a volt a microsecond at best. For anything faster take the [072](Dual-JFET-op-amp-VT072).

## Leads

| Lead | What it is for |
|---|---|
| **V+** | Positive supply, up to 22 V above ground. |
| **V-** | Negative supply, as far below. |
| **IN+** | Pushes OUT up as it rises. |
| **IN-** | Pushes OUT down as it rises. Feedback comes back here. |
| **OUT** | Output, about 25 mA at most. |
| **NUL1** | Offset trim: a 10 kΩ potentiometer between NUL1 and NUL2, its wiper on V-. |
| **NUL2** | The other end of the trim. |
| **NC** | Not connected. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp_single-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × Op-Amp (VT741) |
