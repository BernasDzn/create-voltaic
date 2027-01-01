[Machines and lights](Machines-and-lights) › Motors

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-dc_motor.png" alt="DC Motor" width="320" align="right">

**Turns DC into shaft power. 128 RPM at 120 V, and its speed follows the voltage.**

Current follows load. Light on stress, it takes a couple of amps; at its full 2.4 kW, 20 A; held still, twenty times that. Put a fuse in front of it.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-dc_motor-18.png" alt="Load it and the speed drops a little while the current climbs.">

*Load it and the speed drops a little while the current climbs.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Run it at 160 RPM without raising the voltage past 130 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-dc_motor-18-b.png" alt="The same circuit, solved">

</details>

## Changing its speed

| How | What you get |
|---|---|
| Supply voltage | Speed in proportion. The best way, with a [Ward Leonard drive](A-drive-with-a-handle) in front. |
| Field rheostat | **Hold right-click on it and drag**, 80 to 120 %. A weaker field runs it *faster*, with less torque per amp. |
| Resistor bank in the + wire | Slower, and the speed then sags with every bit of load. |

> **Warning:** On AC it only hums and heats. Put a [Mercury-Arc Rectifier](Mercury-Arc-Rectifier) in front.

## Terminals

| Terminal | What it is for |
|---|---|
| **armature +** | The supply. Swap + and − of the armature alone to reverse it. |
| **armature −** | The supply's return. |
| **field F+** | The field winding. Leave F+ and F− empty and it feeds itself. |
| **field F−** | The field's other end. |
| **Earth (frame)** | The iron frame. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/machines-dc_motor-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Copper Ingot, 2 × Iron Ingot, Shaft, Andesite Casing, Brass Ingot | DC Motor |

## Used to make

[Control Rod Drive](Control-Rod-Drive), [Traction Motor](Electric-railway)

## See also

| | |
|---|---|
| **[A drive with a handle](A-drive-with-a-handle)** | From full speed ahead through standstill to full speed back, with full torque at every point. The Ward Leonard drive. |
| **[Field Controller](Field-Controller)** | A lever that swings a generator's field from full reverse to full forward. |
| **[Induction Motor](Induction-Motor)** | A plain, sturdy AC motor. Holds just under 128 RPM at 50 Hz, whatever the load. |
