---
item: frequency_meter
block: frequency_meter[face=wall,facing=south]
group: panel
order: 3
summary: Reads an AC line's frequency, 45 to 55 Hz.
tags: hertz, meter, ac
see: power/alternator
terminals:
  +: Across the AC line.
  -: The line's other wire.
---
Frequency follows the alternator's shaft: 128 RPM gives 50 Hz. A line that drops below 49 Hz is a line whose engine can't keep up.

```rig
block: alt alternator[facing=south] 0 0 0 rpm=128
block: fm frequency_meter[face=wall,facing=south] 4 1 0
wall:
wire: alt.line_a fm.+ light
wire: alt.line_b fm.- light
slider: alt.rpm 110..145 = 128 | Shaft speed, RPM
read: fm.reading | Frequency, Hz
warm: 5
tall: 180
```
