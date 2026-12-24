---
title: Light your first lamp
group: first
order: 3
icon: dynamo
summary: The same loop in the world, from a water wheel.
tags: build, tutorial, start, survival, beginner, spool
see: power/dynamo, machines/lamp, wiring/wire
---
## What to make

```recipe
item: dynamo
item: incandescent_lamp
item: lamp_bulb_120v_100w
item: copper_wire_light
```

A [Knife Switch](item:voltaic:knife_switch) is worth having too.

## Put it together

1. **Turn a shaft at 128 RPM.** A water wheel is slow, so gear it up: each large cog driving a small one doubles the speed. A [Dynamo](item:voltaic:dynamo) makes 120 V at 128 RPM and next to nothing below 80.
2. **Set the dynamo down** with its shaft end on yours.
3. **Set the lamp socket down** and put the bulb in with a right-click.
4. **String the wires.** Hold the spool and look at the dynamo: its terminals light up, and the one you would pick is white. Right-click the **+**, then right-click the lamp's **+**. Do the same from **−** to **−**.
5. It glows. The dynamo needs a few seconds to build up.

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=40
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 3 0 0
wire: dyn.+ lamp.+
wire: lamp.- dyn.-
slider: dyn.rpm 0..256 = 40 | Shaft speed, RPM
read: dyn.volts | Dynamo
read: lamp.brightness * 100 | Brightness, %
goal: Get the lamp to full brightness | lamp.brightness > 0.9 and lamp.volts < 135
solve: dyn.rpm=128 wait=10
caption: This is what a shaft that is too slow looks like. Speed it up.
```

## Wrong wire?

Hold a [Wire Cutter](item:voltaic:wire_cutter) and aim anywhere along the wire: it lights up. Right-click and the copper comes back to you.

> [!WARNING]
> At 256 RPM the dynamo gives twice its voltage, and four times the heat in the bulb. It will be bright, and short.
