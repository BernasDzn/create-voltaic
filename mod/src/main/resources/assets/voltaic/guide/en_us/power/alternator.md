---
item: alternator
group: generate
order: 3
summary: Makes 2400 V AC at 50 Hz, up to 40 kVA. 3 × 3 × 2 blocks.
tags: generator, ac, multiblock, high voltage, exciter, slip rings, synchronise, hertz
see: power/transformer, power/capacitor_bank, instruments/synchroscope, builds/synchronising
terminals:
  line_a: The line. It swings 3400 V above and below the other one, fifty times a second.
  line_b: The other line. Earth this one if you want a neutral.
  field+: The rotor's field, through the slip rings. Leave F+ and F− empty and the exciter feeds it.
  field-: The other slip ring.
  earth: The iron frame.
---
High voltage carries power a long way on thin cable. Step it down at the far end with a [Power Transformer](item:voltaic:power_transformer).

Place it like the [Station Dynamo](guide:power/station_dynamo#placing-it): it stands on the block you click and takes its shaft in the middle of the front.

```rig
block: alt alternator[facing=south] 0 0 0 rpm=128
block: tr power_transformer[facing=south] 5 0 0
block: m induction_motor[facing=south] 7 0 0 load=0.4
wire: alt.line_a tr.high+ medium
wire: alt.line_b tr.high- medium
wire: tr.low+ m.+ medium
wire: tr.low- m.- medium
tall: 200
slider: alt.rpm 64..160 = 128 | Shaft speed, RPM
slider: alt.excitation 0.8..1.2 = 1 | Field rheostat
read: tr.hv | High side
read: tr.lv | Low side
read: alt.hz | Frequency
read: m.rpm | Motor
warm: 13
caption: An induction motor on the end of an AC line follows the alternator's speed.
```

## Speed and field

- **Speed sets the frequency**: 50 Hz at 128 RPM. The voltage follows it too.
- **The field sets the voltage.** Sneak-right-click with an empty hand to step the [rheostat](term:rheostat): 80, 90, 100, 110 or 120 %. More field also makes it supply more [reactive power](term:reactive-power), which motors ask for.
- A new alternator takes a few seconds to build up, while the small exciter dynamo on its own shaft brings up the rotor's field.

Wire F+ or F− and the exciter comes off. A [Voltage Regulator](item:voltaic:voltage_regulator) with its pile [in series](term:series) with a 125 V battery then holds the line voltage at any load.

## Two on one line

Two alternators must turn at the same speed and in step before you join them. Watch a [Synchroscope](item:voltaic:synchroscope) across an open breaker and close it when the needle stands still at the top. Close it out of step and a surge of current trips the breaker at best. [Try it here](guide:builds/synchronising).
