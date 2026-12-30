---
title: Hold the volts
group: power
order: 9
icon: voltage_regulator
summary: A generator whose lamps don't dip when the heater comes on.
tags: challenge, regulator, avr, steady, sag, voltage, rheostat
see: power/voltage_regulator, power/dynamo, principles/feedback
---
Switch a heater on beside a lamp, and the lamp goes dim. The dynamo pushes more current through its own copper, loses volts there, and with them some of its field. Something has to turn the field up again.

```challenge
id: steady
```

- Give it a load that changes by **5 A or more**: a [heater](item:voltaic:electric_heater) on a switch takes 17 A at 120 V. Hold right-click on it and drag to turn it down.
- Throw the switch, and wait a few seconds until the volts are still. Both settings must be seen within half a minute.
- A dip on the way is fine. It counts where the volts come to rest.
- A [Voltage Regulator](item:voltaic:voltage_regulator) has a stack of carbon discs in the dynamo's field, and squeezes it as the volts fall. Turn the shaft a little faster than needed, so that it has something to give: 140 to 160 RPM.
- The shaft must have the power: 5 A at 120 V are 600 SU, and the whole heater wants 2100.

## ? Show me one that works

```rig
block: _ create:creative_motor[facing=south] 0 0 -1
block: dyn dynamo[facing=south] 0 0 0 rpm=150
block: avr voltage_regulator[face=wall,facing=south] 1 1 0 setpoint=120
block: sw knife_switch[facing=east] 3 0 0
block: h electric_heater[facing=north] 5 0 0
wall:
wire: dyn.+ avr.sense+ light
wire: dyn.- avr.sense- light
wire: dyn.+ avr.pile_a light
wire: avr.pile_b dyn.field+ light
wire: dyn.field- dyn.- light
wire: dyn.+ sw.line medium
wire: sw.load h.+ medium
wire: h.- dyn.- medium
toggle: sw.closed | Heater
read: dyn.volts | Dynamo
read: dyn.amps | Load
read: avr.ohms | Carbon pile
plot: dyn.volts 0..130 | Dynamo, V
span: 20
warm: 14
goal: Switch the heater on, and hold 116 V | dyn.amps > 5 and dyn.volts > 116
solve: sw.closed=1 wait=6
caption: The dynamo's F+ no longer goes to its own +, but through the regulator's pile.
```
