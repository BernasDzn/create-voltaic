[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-hex_schmitt.png" alt="Hex Schmitt inverter (VT4014)" width="320" align="right">

**Six inverters that ignore noise: they switch at one voltage going up and at another coming down.**

An ordinary gate that gets a slow or shaky input switches back and forth while it passes the middle. This one waits until the input is well past, and then won't change its mind until it has come well back. In between, it stays as it was.

That gap makes the shortest oscillator there is: one resistor, one capacitor and one gate.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-hex_schmitt-15.png" alt="The capacitor chases the output, and each time it gets there the output turns round. The two turning points are the gate's thresholds.">

*The capacitor chases the output, and each time it gets there the output turns round. The two turning points are the gate's thresholds.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

- **A button without bounce:** 10 kΩ to VCC, the [button](Button) to ground, 0.1 µF across it, and into the gate.
- **A light or heat switch:** a [photocell](Photocell-LDR) and a resistor as a divider, straight into the gate.
- **A clock** for counters, as above. For a steadier one use a [timer](Timer-VT555).

Tie the inputs of gates you don't use to GND or VCC. An input left open keeps whatever charge it had, and its gate may answer to anything. (The demo leaves them out, to keep the drawing clear.)

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1A** | First inverter's input; the others are numbered 2 to 6. |
| **1Y** | First inverter's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-hex_schmitt-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Hex Schmitt Inverter (VT4014) |
