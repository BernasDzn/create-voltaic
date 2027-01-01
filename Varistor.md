[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-varistor.png" alt="Varistor" width="320" align="right">

**Lets nothing through below its voltage, and swallows anything above.**

Put it across what you want to protect. At its rated voltage it goes from megohms to a few ohms, in either direction, and turns the spike into heat.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-varistor-10.png" alt="Below the rating the output follows the line. Above it, the varistor takes the rest through the resistor.">

*Below the rating the output follows the line. Above it, the varistor takes the rest through the resistor.*

Across the supply pins of a board on a line in the open it also takes what [lightning](Lightning) nearby leaves over. Four of them renew the discs of a [Surge Arrester](Surge-Arrester).

## What kills it

A long overvoltage. It is made for spikes, and sheds only a quarter of a watt: past about four times that it **fails short**. So put a [fuse](Fuse) in front of it, and a dead varistor blows the fuse instead of burning on.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-varistor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Zinc Nugget, Lapis Lazuli, Copper Nugget | 4 × Varistor |

## Used to make

[Surge Arrester](Surge-Arrester)

## See also

| | |
|---|---|
| **[Transient suppressor (TVS)](Transient-suppressor-TVS)** | A clamp: does nothing until a spike comes, then holds it to its value. |
| **[Fuse](Fuse)** | A wire thin enough to melt first. Its value is the current it carries for ever. |
