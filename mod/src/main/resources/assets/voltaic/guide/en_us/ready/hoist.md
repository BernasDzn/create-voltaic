---
title: Goods hoist
group: work
order: 4
icon: dc_motor
summary: UP, STOP and DOWN for a platform on a rope, with a motor that reverses by its field.
tags: hoist, lift, elevator, crane, motor, reverse, h-bridge, field, contactor, rope pulley
see: parts/motor_driver, machines/dc_motor, builds/crane, builds/ward_leonard
---
```machine
file: hoist
```

1. Lever down.
2. **DOWN** and **UP** send the platform the whole way; it stops by itself. **STOP** stops it anywhere.
3. While it goes, the other key turns it round. It pauses first, until the motor's field has changed sides.

It has nine blocks to stand on. For things that must stay on it, glue them.

## Inside

| Board | Does |
|---|---|
| Desk | three keys and their lamps |
| Logic | two latches that throw each other out, and two [comparators](guide:parts/comparator_dual): one waits for the field, one ends the trip |
| Field | an [H-bridge](guide:parts/motor_driver) sends the field's current one way or the other |
| Drive | an [optocoupler](guide:parts/optocoupler) and an [IGBT](guide:parts/igbt) for the contactor in the armature's wire |

To reverse a [motor](item:voltaic:dc_motor) you turn either its armature's current or its field's. The armature takes tens of amperes and the field a tenth of one, so this one turns the field, with a chip. The [Ward Leonard crane](guide:builds/ward_leonard) does it with a generator.
