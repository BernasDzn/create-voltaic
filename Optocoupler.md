[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-optocoupler.png" alt="Optocoupler" width="320" align="right">

**An LED shining on a transistor across a gap: a signal gets through, no current does.**

Light the LED on one side and the transistor on the other conducts. Nothing else joins them, so the two sides can sit hundreds of volts apart, or on [grounds](Glossary#ground) that must not meet.

Its value is how much current comes out for each milliamp in: at 100 % they are the same.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-optocoupler-15.png" alt="Click IN1. The green LED lights through the coupler, not through a wire.">

*Click IN1. The green LED lights through the coupler, not through a wire.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

Treat the LED side as an LED: 5 to 10 mA through a resistor. The other side is a switch to ground: load or pull-up on C, E on ground. Give each side a ground of its own when the point is to keep them apart.

## What kills it

About 60 mA through its LED, or 0.3 W in all. Its transistor is a small one: let it switch a [Darlington](Darlington-transistor) or a [triac](Triac), not a motor.

## Leads

| Lead | What it is for |
|---|---|
| **A** | LED anode. |
| **K** | LED cathode. |
| **C** | Transistor collector. |
| **E** | Transistor emitter. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-optocoupler-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | LED, Phototransistor, White Dye | Optocoupler |
