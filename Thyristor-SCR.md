[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-scr.png" alt="Thyristor (SCR)" width="320" align="right">

**A diode that waits for a pulse on its gate, then stays on until its current stops.**

A thyristor blocks until its gate gets a small current, its value. From then on it holds itself on, and the gate has no more say. Only when the current through it stops does it let go.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-scr-12.png" alt="The left-hand button (B1) fires the gate. The other one (B2) shorts the thyristor, so its own current stops: when you let go, the lamp is out.">

*The left-hand button (B1) fires the gate. The other one (B2) shorts the thyristor, so its own current stops: when you let go, the lamp is out.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the lamp and let go of the button

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-scr-12-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Load between the supply and the [anode](Glossary#anode), [cathode](Glossary#cathode) on ground. Fire the gate through a resistor that gives it two or three times its value.

- **On DC** it is a latch: an alarm that stays on, or a crowbar that shorts a supply gone too high so that its fuse blows.
- **On AC** the current stops by itself every half cycle, so it has to be fired again each time. Fire it late and less gets through.

## What kills it

Heat past 8 W: about 8 A at its volt of drop.

## Leads

| Lead | What it is for |
|---|---|
| **G** | Gate. A pulse of a few milliamps fires it. |
| **A** | Anode, to the load. |
| **K** | Cathode, usually ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-scr-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | NPN Transistor, PNP Transistor, Iron Sheet | Thyristor |

## Used to make

Triac
