[Power](Power) › Changing it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-transformer.png" alt="Power Transformer" width="320" align="right">

**Trades 2400 V for 240 V and back. AC only. 2 × 2 × 2 blocks, 25 kVA.**

Two windings share one iron core. The ten-to-one ratio of their turns is the ratio of their voltages, whichever side you feed.

It faces you when placed: the block you click becomes its front right corner, and it fills one block further left and one further away.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-transformer-20.png" alt="A tenth of the voltage, ten times the current: the power is the same on both sides.">

*A tenth of the voltage, ten times the current: the power is the same on both sides.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- **Hold right-click on it and drag** to move the tap in steps of 5 %, from −10 % to +10 %. Use it to make up for what a long line loses.
- Overloaded, its oil heats. Goggles say so before anything fails.

> **Danger:** Never connect it to DC. Only a *changing* field links the windings. On DC the core saturates, and nothing but the wire's own resistance holds the current back until a fuse goes, or the wire does.

## Terminals

| Terminal | What it is for |
|---|---|
| **2400 V +** | High side, 2400 V: the tall bushings at the back. |
| **2400 V −** | The other high-side bushing. |
| **240 V +** | Low side, 240 V: the short bushings at the front. |
| **240 V −** | The other low-side bushing. Earth it to make a neutral. |
| **Earth (frame)** | The tank. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-transformer-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × Terracotta, [Heavy Copper Cable](Wires), 2 × [Medium Copper Cable](Wires), Fluid Tank, 2 × Iron Sheet, Block of Iron | Power Transformer |

## Used to make

[Tesla Coil](Tesla-Coil)

## See also

| | |
|---|---|
| **[Alternator](Alternator)** | Makes 2400 V AC at 50 Hz, up to 40 kVA. 3 × 3 × 2 blocks. |
| **[Mercury-Arc Rectifier](Mercury-Arc-Rectifier)** | Turns 240 V AC into 120 V DC, up to 10 kW, one way only. |
| **[Coils, iron and magnets](Coils-iron-and-magnets)** | Current makes magnetism, and changing magnetism makes voltage. Generators, motors and transformers are those two sentences. |
| **[Why high voltage carries far](Why-high-voltage-carries-far)** | The same power at ten times the voltage loses a hundredth in the wire. |
