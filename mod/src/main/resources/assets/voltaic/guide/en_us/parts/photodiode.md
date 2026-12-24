---
part: PHOTODIODE
order: 3
summary: Turns light into current, fast and in exact proportion.
tags: light, sensor, solar, lux meter, pin
see: parts/photocell, parts/phototransistor, parts/opamp
---
Light pushes a current out of its [anode](term:anode), in step with the light and with its **area**, which is its value. Left open it is a tiny solar cell of half a volt. Shorted, or into an op-amp, it is a light meter.

```demo
supply: 5
part: PD 3,3 up 20
part: R 1,3 down 100k
trace: 3,2 3,0 0,0
trace: 3,3 1,3
trace: 1,4 1,5 0,5
trace: 3,3 5,3
pin: VCC 0,0
pin: GND 0,5
pin: OUT 5,3
slider: light 1..100k log = 300 | Light, lux
read: PD1.amps | Current, A
read: OUT1 | Output, V
caption: Held backwards by the supply, it lets through only what the light makes.
```
