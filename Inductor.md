[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-inductor.png" alt="Inductor" width="320" align="right">

**A coil. Its current can't change in an instant, and it will make any voltage it takes to have it so.**

The capacitor's mirror image: **V = L × dI/dt**. Put a voltage across it and the current climbs steadily; take the voltage away and the current wants to go on.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-inductor-10.png" alt="Open the switch and the current carries on, round through the diode, until it dies away.">

*Open the switch and the current carries on, round through the diode, until it dies away.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Build the current up, then switch off and catch it in the diode

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-inductor-10-b.png" alt="The same circuit, solved">

</details>

## The kick

Open a switch in a coil's circuit and the current has nowhere to go. The voltage shoots up until it finds a way: an arc across the switch, or through your transistor. Give it a way: a [diode](Diode) across the coil, pointing back at the supply. Relays, motors, buzzers and electromagnets are all coils.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-inductor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Iron Nugget, [Light Copper Wire](Wires) | 8 × Inductor |

## Used to make

[Inverter](Inverter), [Solar Charger](Solar-Charger)

## See also

| | |
|---|---|
| **[Coils, iron and magnets](Coils-iron-and-magnets)** | Current makes magnetism, and changing magnetism makes voltage. Generators, motors and transformers are those two sentences. |
| **[Diode](Diode)** | A one-way valve for current. With a value set, a zener that holds a voltage. |
| **[Tuning coil](Tuning-coil)** | A coil with a slider. Together with a capacitor it picks one frequency out of all of them. |
