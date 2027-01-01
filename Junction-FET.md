[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-jfet.png" alt="Junction FET" width="320" align="right">

**A transistor that is on until you pull its gate below its source.**

Other transistors are off until you drive them. A JFET is **on** with its gate at its source, and pinches off as the gate goes negative. At the **pinch-off voltage**, its value, it is shut.

Its gate is a reversed diode, so it takes nothing from what it listens to. That suits it to the first stage after an aerial, a microphone or a crystal.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-jfet-14.png" alt="330 Ω to 9 V on the drain, the source on ground. Pull the gate down.">

*330 Ω to 9 V on the drain, the source on ground. Pull the gate down.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Pinch it off

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-jfet-14-b.png" alt="The same circuit, solved">

</details>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-jfet-36.png" alt="At zero volts it passes 5 mA for each volt of pinch-off.">

*At zero volts it passes 5 mA for each volt of pinch-off.*

## Wiring it

You rarely need a negative supply. Put a resistor between the source and ground: the current lifts the source, and the gate, tied to ground through 1 MΩ, is then negative by comparison.

With the gate tied straight to the source, it is a two-lead part that holds its current steady.

## Leads

| Lead | What it is for |
|---|---|
| **G** | Gate. Draws no current as long as it stays at or below the source. |
| **D** | Drain. |
| **S** | Source. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-jfet-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Polished Rose Quartz, 2 × Redstone Dust, Iron Nugget | 4 × Junction FET |
