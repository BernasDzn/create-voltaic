---
item: creative_electronic_load
block: creative_electronic_load[face=floor,facing=south]
group: load
order: 1
summary: Draws exactly what you tell it, to test generators, batteries and lines.
tags: load, constant current, constant power, constant resistance, dummy
terminals:
  +: Across the supply under test. Either way round, and on AC.
  -: The other side.
---
| Mode | It |
|---|---|
| **CR** | is a resistor |
| **CC** | draws a set current, as long as there is about a volt to work with |
| **CP** | draws a set power, whatever the voltage |

The panel shows its curve and where it is working on it.

Constant power is how a switched-mode supply or a regulated motor behaves, and it has a trap: as the voltage sags it draws *more* current, which makes the voltage sag further. Past a point a weak line collapses.

```rig
block: src creative_dc_source[face=floor,facing=south] 0 0 0 voltage=120 resistance=1
block: load creative_electronic_load[face=floor,facing=south] 2 0 0 mode=2 power=1000
wire: src.+ load.+ heavy
wire: src.- load.- heavy
slider: load.power 100..5000 = 1000 | Power, W
read: load.volts | Voltage
read: load.amps | Current
read: load.watts | Power it gets
plot: load.volts | Voltage, V
goal: Find where the supply collapses | load.volts < 40
solve: load.power=4500 wait=3
caption: 120 V behind 1 Ω can give 3.6 kW and no more.
```
