---
title: Boards that notice things
group: boards
order: 1
icon: photocell
summary: Heat, dark, noise, speed and iron. Five boards that are ready in the drafting table.
tags: sensor, thermostat, daylight, governor, sound, metal detector, comparator, threshold, automatic
see: parts/opamp, parts/thermistor, parts/photocell, principles/feedback
---
Open the saved layouts at a [Drafting Table](item:voltaic:drafting_table) (the folder) and choose from the group *Sensors*. They all run on 12 V and give about 10 V at OUT when they mean yes. A comparator beside the board reads that; so does a transistor with a relay behind it.

They share one idea. The sensor and a resistor divide the supply, a potentiometer sets another voltage, and an [op-amp](guide:parts/opamp) says which is higher. A resistor back from its output keeps it from dithering on the edge.

## Thermostat

On while the air at the board is colder than you set. Put it beside the furnace it watches.

```demo
layout: sensors/thermostat
temperature: 20
slider: temperature 0..120 = 20 | Air at the board, °C
slider: T1.set 0..1 = 0.5 | SET
read: OUT1 | Output, V
goal: Warm it until it switches off | OUT1 < 2
solve: temperature=110 wait=10
```

## Daylight switch

On in the dark. Lamps count as light too, so keep it away from the ones it switches.

```demo
layout: sensors/daylight_switch
light: 300
slider: light 0.1..10k log = 300 | Light, lux
slider: T1.set 0..1 = 0.5 | SET
read: OUT1 | Output, V
goal: Switch it on | OUT1 > 8
solve: light=0.5 wait=15
```

## Speed governor

A small dynamo on the shaft tells it the speed. OUT rises smoothly above half speed. Feed it to whatever brakes or loads the shaft.

```demo
layout: sensors/speed_governor
slider: TACHO 0..24 = 6 | Small dynamo, V
slider: T1.set 0..1 = 0.5 | SET
read: OUT1 | Output, V
goal: Half open: 4 to 7 V | OUT1 > 4 and OUT1 < 7
solve: TACHO=11 wait=0.5
solve: TACHO=11.5 wait=0.5
solve: TACHO=12 wait=0.5
solve: TACHO=12.5 wait=0.5
solve: TACHO=13 wait=0.5
solve: TACHO=14 wait=0.5
```

## Metal detector

Its search coil is part of an oscillator, and iron near it pulls the pace off. Turn **NULL** until the LED just goes out with nothing near.

```demo
layout: sensors/metal_detector
speed: 0.2
warm: 0.3
slider: iron 0..1 = 0 | Iron near the coil
slider: T1.set 0..1 = 0.8 | NULL
read: OUT1 | Output, V
goal: Silence it, with no iron near | OUT1 < 1 and iron < 0.01
goal: Now find iron | OUT1 > 8 and iron > 0.01 and T1.set < 0.58
solve: T1.set=0.5 wait=0.3
solve: iron=0.1 wait=0.3
```

## Sound trigger

A bang, a bell or a note block close by switches it on for two or three seconds. Try that one in the world: this page has no ears.
