[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-transformer.png" alt="Transformer" width="320" align="right">

**A small iron-cored transformer that changes an AC voltage and keeps two circuits apart.**

Two windings on one iron core. The voltage on the secondary is the primary's divided by the part's value, its **turns ratio**: 10 makes 12 V out of 120 V. Current goes the other way, and no metal joins the two sides.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-transformer-13.png" alt="50 Hz into the primary, 1 kΩ on the secondary. Below 1 it steps up.">

*50 Hz into the primary, 1 kΩ on the secondary. Below 1 it steps up.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

AC on P1 and P2, the load on S1 and S2. The ratio works backwards too. For a DC supply, follow it with a [bridge rectifier](Bridge-rectifier) and an [electrolytic](Electrolytic-capacitor).

It is a 5 VA part: good for 0.4 A at 12 V, with a volt or so lost in the windings on the way.

## What kills it

- **Direct current.** A steady voltage doesn't change, so nothing comes out, and only the primary's 120 Ω of wire limits the current. It cooks.
- **Too many volts or too few hertz.** The core fills with flux a little above 240 V at 50 Hz, and the primary then draws far more than its share.
- **A shorted secondary.**

## Leads

| Lead | What it is for |
|---|---|
| **P1** | Start of the primary (the dot). |
| **P2** | End of the primary. |
| **S1** | Start of the secondary (the dot), in step with P1. |
| **S2** | End of the secondary. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-transformer-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | 2 × Iron Sheet, 2 × [Light Copper Wire](Wires), Paper | Board Transformer |

## Used to make

[Network Port](Network-Port)
