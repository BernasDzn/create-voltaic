[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-tvs.png" alt="Transient suppressor (TVS)" width="320" align="right">

**A clamp: does nothing until a spike comes, then holds it to its value.**

A TVS sits across a line and stays out of the way. When the voltage passes its value, in either direction, it conducts as hard as it has to and holds the line there.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-tvs-8.png" alt="40 V peaks arrive through 1 kΩ. Whatever is above the clamp is taken off, both ways.">

*40 V peaks arrive through 1 kΩ. Whatever is above the clamp is taken off, both ways.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

From the line to ground, either way round, close to where the trouble comes in. Choose a value a little above the highest voltage the line has in normal use.

It needs something in front to take the rest of the voltage: a resistor, or the wire and source themselves.

## What kills it

It is made for spikes. Holding a steady overvoltage it sheds 1.5 W; past about 2 W it fails short within seconds, which at least protects what is behind it. For that job, put a [fuse](Fuse) in front.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-tvs-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | 2 × Diode, Lapis Lazuli | 2 × Transient Suppressor |
