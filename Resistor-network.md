[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-resistor_network.png" alt="Resistor network" width="320" align="right">

**Eight equal resistors in one strip, with one end of each joined at COM.**

Eight lamps need eight resistors, and so do eight pull-ups. This is one part that does either, in a row nine points long.

Its value is that of **each** resistor, not of the lot.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-resistor_network-13.png" alt="Click an input to light its LED. All four share one strip, with COM on ground.">

*Click an input to light its LED. All four share one strip, with COM on ground.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

- **For LEDs:** COM to ground, each LED's [cathode](Glossary#cathode) to a lead of its own.
- **As pull-ups:** COM to VCC, each lead to a line that something else pulls down: a [button](Button), a [comparator](Dual-comparator-VT393), a [decoder](3-to-8-decoder-VT4138).
- **As pull-downs:** the same with COM on ground, so open inputs read low.

Leads you don't use can stay empty.

## Leads

| Lead | What it is for |
|---|---|
| **COM** | The end all eight share. The dot marks it. |
| **1** | The free end of the first resistor; 2 to 8 follow along the strip. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-resistor_network-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | 8 × Resistor, Clay Ball | Resistor Network |
