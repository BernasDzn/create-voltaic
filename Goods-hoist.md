[Machines to print](Machines-to-print) › The workshop

**UP, STOP and DOWN for a platform on a rope, with a motor that reverses by its field.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-hoist-10.png" alt="Goods hoist, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-hoist-10-b.png" alt="Goods hoist, opened">

</details>

1. Lever down.
2. **DOWN** and **UP** send the platform the whole way; it stops by itself. **STOP** stops it anywhere.
3. While it goes, the other key turns it round. It pauses first, until the motor's field has changed sides.

It has nine blocks to stand on. For things that must stay on it, glue them.

## Inside

| Board | Does |
|---|---|
| Desk | three keys and their lamps |
| Logic | two latches that throw each other out, and two [comparators](Dual-comparator-VT393): one waits for the field, one ends the trip |
| Field | an [H-bridge](Motor-driver-VT293) sends the field's current one way or the other |
| Drive | an [optocoupler](Optocoupler) and an [IGBT](IGBT) for the contactor in the armature's wire |

To reverse a [motor](DC-Motor) you turn either its armature's current or its field's. The armature takes tens of amperes and the field a tenth of one, so this one turns the field, with a chip. The [Ward Leonard crane](A-drive-with-a-handle) does it with a generator.

## See also

| | |
|---|---|
| **[Motor driver (VT293)](Motor-driver-VT293)** | Two H-bridges: run two motors forwards, backwards or not at all. |
| **[DC Motor](DC-Motor)** | Turns DC into shaft power. 128 RPM at 120 V, and its speed follows the voltage. |
| **[A crane that holds without power](A-crane-that-holds-without-power)** | A lifting magnet on a rope pulley or a gantry. Grab, carry, let go. |
| **[A drive with a handle](A-drive-with-a-handle)** | From full speed ahead through standstill to full speed back, with full torque at every point. The Ward Leonard drive. |
