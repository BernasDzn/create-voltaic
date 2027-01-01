[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-ferrite.png" alt="Ferrite bead" width="320" align="right">

**A bead that lets direct current through and turns radio frequency into heat.**

To direct current and to anything slow, a ferrite bead is a piece of wire. To radio frequency it is a resistor, and what it takes from the signal it warms away. That makes it the easy cure for a supply that carries hiss from one half of a board into the other.

Its value is its [impedance](Glossary#impedance) at 100 MHz. Lower down it is less, in step with the frequency.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-ferrite-10.png" alt="Ten million cycles a second into 50 Ω. A bigger bead leaves less of it. Time runs slowed down thirty million times.">

*Ten million cycles a second into 50 Ω. A bigger bead leaves less of it. Time runs slowed down thirty million times.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

In series with the supply of whatever is noisy, or whatever is easily disturbed, with a [capacitor](Capacitor) to ground on the quiet side. Either way round.

## Good to know

A bead does nothing for hum or for a slow ripple. For those use a real [inductor](Inductor), or an [electrolytic](Electrolytic-capacitor).

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-ferrite-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | 2 × Iron Nugget, Clay Ball, Copper Nugget | 4 × Ferrite Bead |
