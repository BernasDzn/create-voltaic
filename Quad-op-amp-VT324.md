[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp_quad.png" alt="Quad op-amp (VT324)" width="320" align="right">

**Four op-amps that run on one supply and work right down to ground.**

Four of the amplifiers in a [358](Dual-op-amp-VT358). Their inputs accept ground itself, so one battery is enough for sensors that start at zero.

A signal that swings **both** ways needs a middle to swing round. One of the four can make it.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp_quad-16.png" alt="The second amplifier copies a divider's 4.5 V for the first to swing round. The gain is R4 over R3, and it comes out upside down.">

*The second amplifier copies a divider's 4.5 V for the first to swing round. The gain is R4 over R3, and it comes out upside down.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

An amplifier you don't use should not be left to wander: join its output to its - input and its + input to ground.

## Good to know

- The output falls to within a few millivolts of ground, but stops 1.5 V short of VCC.
- It gives about 40 mA and is slow, half a volt a microsecond.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 32 V. |
| **GND** | Ground, or a negative supply. |
| **1IN+** | First amplifier's + input. The others are numbered 2 to 4. |
| **1IN-** | First amplifier's - input. |
| **1OUT** | First amplifier's output: from ground to about 1.5 V below VCC. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp_quad-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 2 × Quad Op-Amp (VT324) |
