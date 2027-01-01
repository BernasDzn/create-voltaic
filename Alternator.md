[Power](Power) › Generators

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-alternator.png" alt="Alternator" width="320" align="right">

**Makes 2400 V AC at 50 Hz, up to 40 kVA. 3 × 3 × 2 blocks.**

High voltage carries power a long way on thin cable. Step it down at the far end with a [Power Transformer](Power-Transformer).

Place it like the [Station Dynamo](Station-Dynamo#placing-it): it stands on the block you click and takes its shaft in the middle of the front.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-alternator-19.png" alt="An induction motor on the end of an AC line follows the alternator's speed.">

*An induction motor on the end of an AC line follows the alternator's speed.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Speed and field

- **Speed sets the frequency**: 50 Hz at 128 RPM. The voltage follows it too.
- **The field sets the voltage.** Hold right-click on it and drag to set the [rheostat](Glossary#rheostat): 80, 90, 100, 110 or 120 %. More field also makes it supply more [reactive power](Glossary#reactive-power), which motors ask for.
- A new alternator takes a few seconds to build up, while the small exciter dynamo on its own shaft brings up the rotor's field.

Wire F+ or F− and the exciter comes off. A [Voltage Regulator](Voltage-Regulator) with its pile [in series](Glossary#series) with a 125 V battery then holds the line voltage at any load.

## Two on one line

Two alternators must turn at the same speed and in step before you join them. Watch a [Synchroscope](Synchroscope) across an open breaker and close it when the needle stands still at the top. Close it out of step and a surge of current trips the breaker at best. [Try it here](Two-alternators-on-one-line).

## Terminals

| Terminal | What it is for |
|---|---|
| **line A** | The line. It swings 3400 V above and below the other one, fifty times a second. |
| **line B** | The other line. Earth this one if you want a neutral. |
| **field F+** | The rotor's field, through the slip rings. Leave F+ and F− empty and the exciter feeds it. |
| **field F−** | The other slip ring. |
| **Earth (frame)** | The iron frame. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-alternator-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × Copper Sheet, 2 × Brass Casing, 2 × [Heavy Copper Cable](Wires), [Station Dynamo](Station-Dynamo), 2 × Iron Sheet | Alternator |

## See also

| | |
|---|---|
| **[Power Transformer](Power-Transformer)** | Trades 2400 V for 240 V and back. AC only. 2 × 2 × 2 blocks, 25 kVA. |
| **[Capacitor Bank](Capacitor-Bank)** | Cancels the lagging current of motors and furnaces on a 2400 V line. |
| **[Synchroscope](Synchroscope)** | Shows how far apart two AC lines are, and which one is fast. |
| **[Two alternators on one line](Two-alternators-on-one-line)** | Bring the second one to the same speed and the same moment, then join them. |
