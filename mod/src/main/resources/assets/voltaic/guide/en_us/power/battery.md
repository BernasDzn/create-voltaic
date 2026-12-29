---
item: lead_acid_battery
group: store
order: 1
summary: Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops.
tags: accumulator, storage, charge, cell, bank
see: power/dynamo, power/rectifier
terminals:
  +: Red cap. Charges when the circuit holds it above the battery's own voltage, feeds the circuit when it is below.
  -: Blue cap.
---
Put one across your dynamo's output, and turn the dynamo's rheostat up to 132 V: at 120 V nothing would flow in. While the shaft turns, the battery fills; when it stops, the battery takes over without a flicker.

```rig
block: dyn dynamo[facing=south] 0 0 0 rpm=128 rheostat=1.1
block: rec knife_switch[facing=east] 2 0 0
block: bat lead_acid_battery[facing=south] 4 0 0 charge=50
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 6 0 0
wire: dyn.+ rec.line
wire: rec.load bat.+
wire: bat.+ lamp.+
wire: lamp.- bat.-
wire: bat.- dyn.-
toggle: rec.closed | Dynamo switch
slider: dyn.rpm 0..160 = 128 | Shaft speed, RPM
read: -bat.amps | Into the battery, A
read: bat.volts | Battery
read: bat.charge | Charge, %
plot: -bat.amps -10..10 | Into the battery, A
warm: 3
goal: Charge the battery | bat.amps < -1
solve: rec.closed=1 wait=3
caption: Close the switch only when the dynamo's voltage is above the battery's, or the battery drives the dynamo as a motor.
```

## A bank

Place batteries one behind the other with the same facing and [busbars](term:busbar) strap them together [in parallel](term:parallel). Wire to any one of them. Goggles on any battery show the whole bank.

## What to know

- A new battery is half charged. The charge stays with the item when you break it.
- The voltage hardly tells you the charge until the end. Over the last few percent it falls away under load, and then there is nothing until you recharge it.
- A comparator reads the charge, from 0 to 15.
- It can push **hundreds of amps** into a short. Put a [Fuse Box](item:voltaic:fuse_box) or a [Circuit Breaker](item:voltaic:circuit_breaker) right at its + terminal.

```curve
block: bat lead_acid_battery[facing=south] 0 0 0 charge=100
block: load creative_electronic_load[facing=south] 2 0 0 mode=0 resistance=6
wire: bat.+ load.+ heavy
wire: bat.- load.- heavy
x: bat.charge 100..1 | Charge, %
y: bat.volts | Battery, V
series: load.resistance = 1, 3, 12 | Into %s
settle: 0.2
steps: 40
caption: Terminal voltage at three loads. The heavier the load, the more the battery's own resistance drops.
```
