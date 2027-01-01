[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-thermistor.png" alt="Thermistor (NTC)" width="320" align="right">

**Its resistance falls as it warms. Half a thermometer.**

Its value is its resistance at 25 °C. It roughly halves with every 17 °C.

It feels the air where the board stands: the biome, day and night, rain, and fires, lava, furnaces, burners, heaters, ice and snow within two blocks. It follows with a lag of about ten seconds.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-thermistor-12.png" alt="Warmer air, lower output. Swap the two parts for the opposite.">

*Warmer air, lower output. Swap the two parts for the opposite.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Bring the output under 1 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-thermistor-12-b.png" alt="The same circuit, solved">

</details>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-thermistor-32.png" alt="Steepest where the two resistances are equal, so choose the fixed one to match it at the temperature you care about.">

*Steepest where the two resistances are equal, so choose the fixed one to match it at the temperature you care about.*

## What kills it

Its own heat. A few milliamps warm it, which spoils the reading; a lot takes it past 300 °C and it fails open.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-thermistor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | [Light Copper Wire](Wires), Iron Nugget, Clay Ball | Thermistor |

## See also

| | |
|---|---|
| **[Temperature sensor (VT35)](Temperature-sensor-VT35)** | A thermometer: 10 millivolts for every degree Celsius. |
| **[Dual op-amp (VT358)](Dual-op-amp-VT358)** | Two amplifiers that multiply the difference of their inputs by a very large number. |
| **[Boards that notice things](Boards-that-notice-things)** | Heat, dark, noise, speed and iron. Five boards that are ready in the drafting table. |
