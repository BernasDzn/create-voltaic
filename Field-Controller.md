[Power](Power) › Holding the voltage

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-field_controller.png" alt="Field Controller" width="320" align="right">

**A lever that swings a generator's field from full reverse to full forward.**

Two potentiometers across the supply make a reversing bridge, so the output runs smoothly from minus to plus the supply voltage. On a dynamo's field that means the dynamo's voltage follows the handle, both ways round.

- **Hold right-click on it and drag** to move the handle. Ten notches each way from off.
- The field follows in about a second: a winding never changes its current at once.
- A **redstone signal** winds the output back towards off. At 15 the drive stops whichever way it was going, so a limit switch or a detector rail can stop a hoist at the top.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-field_controller-21.png" alt="The shaft never changes speed. Only the field does.">

*The shaft never changes speed. Only the field does.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make the dynamo run backwards at 60 V or more

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-field_controller-21-b.png" alt="The same circuit, solved">

</details>

Its use is the [Ward Leonard drive](A-drive-with-a-handle): this lever, a dynamo and a DC motor make a hoist that starts, stops and reverses at full torque.

## Terminals

| Terminal | What it is for |
|---|---|
| **supply +** | A steady 120 V, from a battery or a small dynamo. |
| **supply −** | The supply's return. |
| **field out +** | To the generator's F+. |
| **field out −** | To the generator's F−. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-field_controller-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Lever, 2 × [Light Copper Wire](Wires), Brass Casing, 3 × Andesite Alloy | Field Controller |

## See also

| | |
|---|---|
| **[A drive with a handle](A-drive-with-a-handle)** | From full speed ahead through standstill to full speed back, with full torque at every point. The Ward Leonard drive. |
| **[Dynamo](Dynamo)** | A small DC generator. Gives 120 V at 128 RPM and up to 20 A. |
| **[DC Motor](DC-Motor)** | Turns DC into shaft power. 128 RPM at 120 V, and its speed follows the voltage. |
