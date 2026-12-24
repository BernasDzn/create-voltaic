---
item: led_pilot_light
block: led_pilot_light[face=wall,facing=south]
group: light
order: 2
summary: A small panel light that comes on and goes off instantly, on DC either way round or on AC.
tags: led, indicator, panel, status, dye
terminals:
  +: Either way round: there is a bridge rectifier inside.
  -: The other post.
---
There is no filament to warm up, so it shows fast things exactly as they are: relay contacts, clocks, Morse. It takes 20 mA and gives light level 9.

- **An empty hand** steps its rated voltage: 6, 12, 24, 48, 120 or 240 V. Sneak to step back. Match it to the supply.
- **A dye** changes the lens: red, amber, green, blue or white.
- On far too much voltage the LED burns out. Right-click with a new one to swap it; the wires stay.

```rig
block: gen creative_function_generator[face=floor,facing=south] 0 0 0 wave=1 frequency=2 amplitude=120 offset=0 impedance=1
block: led led_pilot_light[face=floor,facing=south] 2 0 0
block: lamp incandescent_lamp[facing=up,bulb=120v_60w] 4 0 0
wire: gen.+ led.+ light
wire: led.- gen.- light
wire: gen.+ lamp.+ light
wire: lamp.- gen.- light
slider: gen.offset 0..60 = 0 | Offset, V
slider: gen.frequency 0.5..10 log = 2 | Frequency, Hz
read: led.brightness | LED
read: lamp.brightness | Filament
plot: led.brightness 0..1 | LED
plot: lamp.brightness | Filament
span: 2
caption: The same wave on both. The LED follows every edge; the filament smooths them over.
```
