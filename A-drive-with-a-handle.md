[Things to build](Things-to-build) › Motion

**From full speed ahead through standstill to full speed back, with full torque at every point. The Ward Leonard drive.**

A motor's speed follows its voltage. So give it a dynamo of its own, and turn that dynamo's **field** up and down. The field takes a hundredth of the power, and a handle can steer it. Mine hoists, great lifts and rolling mills ran this way for half a century.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-ward_leonard-12.png" alt="The dynamo's shaft never changes speed. Push the handle over and wait a moment for the field.">

*The dynamo's shaft never changes speed. Push the handle over and wait a moment for the field.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Run it backwards at 60 RPM or more

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-ward_leonard-12-b.png" alt="The same circuit, solved">

</details>

1. The generator: a [Dynamo](Dynamo) on a steady shaft, its field F+ and F− on the [Field Controller](Field-Controller)'s field out.
2. A battery on the controller's supply.
3. The dynamo's + and − straight to the [armature](Glossary#armature) of a [DC Motor](DC-Motor).
4. The motor's own field on the **battery**, so that it stays full at every speed.

> **Important:** Leave the motor's field on its own links and at low voltage its field is weak as well. It then takes a great deal of current for very little torque.

A redstone signal winds the handle back to off, in either direction. So a detector at the top of the shaft stops the lift by itself.

## See also

| | |
|---|---|
| **[Field Controller](Field-Controller)** | A lever that swings a generator's field from full reverse to full forward. |
| **[DC Motor](DC-Motor)** | Turns DC into shaft power. 128 RPM at 120 V, and its speed follows the voltage. |
| **[Dynamo](Dynamo)** | A small DC generator. Gives 120 V at 128 RPM and up to 20 A. |
| **[A motor is a generator](A-motor-is-a-generator)** | Why a motor takes little when it runs free, much when it works, and far too much when it stands still. |
