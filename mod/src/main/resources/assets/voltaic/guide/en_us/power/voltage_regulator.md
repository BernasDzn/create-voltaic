---
item: voltage_regulator
group: control
order: 1
block: voltage_regulator[face=wall,facing=south]
summary: Holds a generator's voltage steady by itself, whatever the load.
tags: avr, carbon pile, automatic, field, setpoint
see: power/dynamo, power/alternator, power/field_controller
terminals:
  sense+: Across the voltage it should hold: the generator's output, or the far end of a long line.
  sense-: The other side of that voltage.
  pile_a: The carbon pile, in series with the generator's field.
  pile_b: The pile's other end. Either way round.
---
A coil across the output pulls on a spring. The spring squeezes a stack of carbon discs in the generator's field circuit. Voltage too high: the coil pulls harder, the stack loosens, its resistance climbs from 4 towards 240 Ω, the field weakens, and the voltage comes back.

It holds a machine within a percent or two from no load to full load, so the lamps no longer dim when a motor starts.

```rig
block: dyn dynamo[facing=south] 0 0 0 rpm=140
block: avr voltage_regulator[face=wall,facing=south] 1 1 0 setpoint=120
block: sw knife_switch[facing=east] 3 0 0
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 2 0 1
block: h electric_heater[facing=north] 5 0 0
wall:
wire: dyn.+ avr.sense+ light
wire: dyn.- avr.sense- light
wire: dyn.+ avr.pile_a light
wire: avr.pile_b dyn.field+ light
wire: dyn.field- dyn.- light
wire: dyn.+ lamp.+ light
wire: lamp.- dyn.- light
wire: dyn.+ sw.line
wire: sw.load h.+
wire: h.- dyn.-
toggle: sw.closed | Heater, 2 kW
slider: avr.setpoint 100..140 = 120 | Voltage to hold, V
slider: dyn.rpm 110..200 = 140 | Shaft speed, RPM
read: dyn.volts | Dynamo
read: avr.ohms | Carbon pile
plot: dyn.volts 0..120 | Dynamo, V
warm: 12
span: 10
tall: 200
goal: Keep 120 V with the heater on | sw.closed > 0 and dyn.volts > 116 and dyn.volts < 124
solve: sw.closed=1 wait=3
solve: sw.closed=1 wait=9
caption: Switch the heater on. The voltage dips, the pile tightens, and it comes back.
```

## Wiring the pile

| Machine | Pile circuit |
|---|---|
| Dynamo | dynamo + → pile → F+, and F− → dynamo −. It still excites itself, through the pile. |
| Alternator | battery + → pile → F+, and F− → battery −. |

**Right-click with an empty hand** to raise the voltage it holds, sneak to lower it: 24 V to 3000 V in steps. On AC it reads the [RMS](term:rms) voltage.

> [!NOTE]
> It can only weaken or restore the field. If the shaft is too slow for the voltage you ask for, the pile is squeezed fully tight and the machine gives what it can. Turn the shaft a little faster than the voltage needs, about 140 RPM for 120 V.
