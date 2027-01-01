[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp_jfet.png" alt="Dual JFET op-amp (VT072)" width="320" align="right">

**Two fast op-amps whose inputs draw next to no current.**

[JFETs](Junction-FET) at the inputs take picoamps, and the output runs ten times faster than an ordinary op-amp's. That makes it the one for sound, for sensors behind megohms, and for circuits that keep a charge on a capacitor.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp_jfet-14.png" alt="An integrator. A square wave goes in and a triangle comes out, because the capacitor fills at a steady rate.">

*An integrator. A square wave goes in and a triangle comes out, because the capacitor fills at a steady rate.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

Give it a split supply, or lift the signal to the middle of a single one (see the [quad op-amp](Quad-op-amp-VT324)). It can't work with its inputs near V-.

> **Warning:** When an input comes within a couple of volts of V-, the output snaps to the **wrong** end. Old hands know this one well.

## Leads

| Lead | What it is for |
|---|---|
| **V+** | Positive supply. |
| **V-** | Negative supply; ground will do if the inputs stay well above it. |
| **1IN+** | First amplifier's + input. The other amplifier's leads start with 2. |
| **1IN-** | First amplifier's - input. |
| **1OUT** | First amplifier's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp_jfet-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × Dual JFET Op-Amp (VT072) |
