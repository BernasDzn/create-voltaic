---
item: nickel_iron_battery
items: nickel_ingot, nickel_nugget
group: store
order: 2
summary: Edison's battery. Nothing you do to it ruins it, but it wants 144 V.
tags: edison, accumulator, storage, charge, cell, bank, nickel, potash, robust
see: power/battery, machines/electrodes, power/dynamo
terminals:
  +: Red cap. Charges when the circuit holds it well above the battery's own voltage, feeds the circuit when it is below.
  -: Blue cap.
---
Ninety-five steel cans of nickel and iron plates in potash. Leave it empty for a year, freeze it, short it, forget it: it doesn't mind. It suits a cabin, an outpost, or a bank that a windmill fills when it likes.

It pays for that with its voltage. It takes little below 140 V, so turn the dynamo's rheostat all the way up, to **144 V**.

```rig
block: dyn dynamo[facing=south] 0 0 0 rpm=128 rheostat=1.1
block: rec knife_switch[facing=east] 2 0 0
block: bat nickel_iron_battery[facing=south] 4 0 0 charge=50
wire: dyn.+ rec.line medium
wire: rec.load bat.+ medium
wire: bat.- dyn.- medium
toggle: rec.closed | Dynamo switch
slider: dyn.rheostat 0.8..1.2 = 1.1 | Dynamo rheostat
read: dyn.volts | Dynamo
read: -bat.amps | Into the battery, A
read: bat.gas | Lost in gas, A
read: bat.charge | Charge, %
warm: 3
goal: Charge it with more than 6 A | bat.amps < -6
solve: rec.closed=1 wait=3
solve: dyn.rheostat=1.2 wait=6
caption: At 132 V it hardly takes anything. Turn the dynamo up.
```

## Against lead-acid

| | [Lead-Acid](item:voltaic:lead_acid_battery) | Nickel-Iron |
|---|---|---|
| Voltage, charge | 120 V, 40 Ah | 114 V, 30 Ah |
| Charge it at | 132 V, 144 V now and then | 144 V |
| Comes back of what you put in | about 83 % | about 70 % |
| At 20 A its voltage falls to | 115 V | 103 V |
| Into a short | 700 A | 300 A |
| Left empty | loses capacity | nothing happens |
| Frost | freezes when flat | down to −30 °C |
| Water | a bucket in many days of hard charging | more: it gasses all the while it charges |

Its voltage swings from 103 to 144 V, so lamps on it burn dim when it works hard and wear faster while it charges. A [Voltage Regulator](item:voltaic:voltage_regulator) on the dynamo keeps the top down.

## Nickel

[Refining copper](guide:machines/electrodes) with the electrodes leaves a **nickel nugget** in every second batch: nickel hides in copper ore. Nine make an ingot. Nickel from other mods works too.

## What to know

- Batteries of this kind strap together into a [bank](guide:power/battery#a-bank), but not with lead-acid ones.
- It needs water like the other: a bucket, a bottle or a pipe. Dry plates give nothing until they are wet again, and then they are as good as before.
- It never needs new plates.
