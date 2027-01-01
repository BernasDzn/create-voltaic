[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-capacitor.png" alt="Capacitor" width="320" align="right">

**Stores charge. Blocks steady current and lets changes through.**

Current flows into it only while its voltage changes: **I = C × dV/dt**. Through a resistor it fills to 63 % in one **time constant**, R × C, and is as good as full after five.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-capacitor-10.png" alt="Close the switch and it fills through 10 kΩ. Open it and it empties through 47 kΩ.">

*Close the switch and it fills through 10 kΩ. Open it and it empties through 47 kΩ.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Fill it past 7 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-capacitor-10-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Either way round.

- **Smoothing:** from a supply to ground, it holds the voltage up through short gaps.
- **Coupling:** [in series](Glossary#series), it passes a signal and stops the DC under it.
- **Timing:** with a resistor, it makes a delay, a [clock](Glossary#clock) or a filter.

For more than a few microfarads, an [Electrolytic Capacitor](Electrolytic-capacitor) is smaller, and cares which way round it goes.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-capacitor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Paper, Copper Sheet | 4 × Capacitor |

## Used to make

[Capacitor Bank](Capacitor-Bank)

## See also

| | |
|---|---|
| **[Things that take their time](Things-that-take-their-time)** | A capacitor holds its voltage steady, a coil holds its current steady. Both need time to change their minds. |
| **[Electrolytic capacitor](Electrolytic-capacitor)** | A big capacitor in a small can, for smoothing supplies and slow timing. It has a + side. |
| **[Resistor](Resistor)** | Limits current. The part you will use most. |
