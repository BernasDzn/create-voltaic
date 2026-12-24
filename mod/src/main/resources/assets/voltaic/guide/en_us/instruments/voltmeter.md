---
item: voltmeter
block: voltmeter[face=wall,facing=south]
group: panel
order: 2
summary: Shows the voltage between its two posts. Goes across, not in series.
tags: meter, needle, volts
see: instruments/ammeter
terminals:
  +: Red post. To the + side of what you measure.
  -: Blue post. To the − side.
---
Wire it across the generator, the battery or the far end of a line. It takes almost no current, so [light wire](item:voltaic:copper_wire_light) will do.

**Hold right-click on it and drag** for the range: 150, 300 or 3000 V. A comparator reads the needle.

```rig
block: dyn dynamo[facing=south] 0 0 0 rpm=128
block: vm voltmeter[face=wall,facing=south] 2 1 0
wall:
wire: dyn.+ vm.+ light
wire: dyn.- vm.- light
slider: dyn.rpm 0..150 = 128 | Shaft speed, RPM
read: vm.reading | Voltmeter, V
warm: 3
caption: Slow the shaft and the needle falls, first in step and then all at once.
```
