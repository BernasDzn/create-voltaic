[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-display.png" alt="Digit stepper" width="320" align="right">

**Counts pulses and shows the digit, 0 to 9. Remembers it without power.**

A drum with the ten digits, a ratchet and two coils. Its value is the coils' voltage. No logic, no code: a button is enough.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-display-14.png" alt="The upper button counts, the lower one resets.">

*The upper button counts, the lower one resets.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Count to 1

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-display-14-b.png" alt="The same circuit, solved">

</details>

It keeps its count when you leave and come back. For fast counting use a [Decade Counter](Decade-counter-VT4090) and a [Seven-Segment Display](Seven-segment-display).

## Leads

| Lead | What it is for |
|---|---|
| **+** | The step coil. One step when the pulse ends. |
| **-** | Common to both coils. |
| **RST** | The reset coil. A pulse here brings back 0. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-display-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Cogwheel, [Light Copper Wire](Wires), Iron Nugget, Paper | Digit Stepper |

## See also

| | |
|---|---|
| **[Decade counter (VT4090)](Decade-counter-VT4090)** | Counts from 0 to 9 and starts again. |
| **[Seven-segment display](Seven-segment-display)** | Eight LEDs shaped into a digit and a point. |
