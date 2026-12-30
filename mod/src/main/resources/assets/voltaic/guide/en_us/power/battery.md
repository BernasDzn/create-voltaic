---
item: lead_acid_battery
group: store
order: 1
summary: Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops.
tags: accumulator, storage, charge, cell, bank, water, sulphate, gassing, freezing, zinc, lead
see: power/inverter, power/solar_charger, power/nickel_iron_battery, power/dynamo, power/rectifier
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

Only batteries of the same kind strap together. A lead-acid and a nickel-iron one want different voltages.

## Charging it

- **132 V** fills it in a few hours and then holds it full. It can stay there for good: the current dies away by itself.
- **144 V** is quicker, but once the battery is nearly full the current splits water into gas. It bubbles, warms up and uses up its water. Do that now and then, not always.
- The last tenth goes in slowly at any voltage.

```curve
block: bat lead_acid_battery[facing=south] 0 0 0 charge=5
block: src creative_dc_source[facing=south] 2 0 0 voltage=132
wire: src.+ bat.+ heavy
wire: src.- bat.- heavy
x: bat.charge 5..99 | Charge, %
y: -bat.amps | Into the battery, A
series: src.voltage = 126, 132, 144 | At %s
settle: 0.3
steps: 40
caption: What a rested battery takes at three voltages. The fuller it is, the less.
```

## A heavy load

The charge sits in the depth of the plates and has to soak to their surface. Draw 4 A and you get nearly all of the 40 Ah; draw 40 A and the voltage gives way when only half is out. The rest isn't lost: let the battery stand for a while and it comes back. Goggles show the charge *at the plates* when it differs from the whole.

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
caption: Terminal voltage at three loads, after a rest at each charge.
```

## Looking after it

| What goes wrong | What to do |
|---|---|
| **Left flat**, below about a third, its plates grow hard sulphate and hold less, a few percent a day. | Charge it. A day or two at 144 V dissolves the sulphate again. |
| **Water** goes with the gas. Below a quarter the plates stand in air and die. | Right-click with a water bucket or bottle, or connect a pipe. A full one holds 2 buckets. |
| **Frost.** Flat, the acid is almost water and freezes at −8 °C. Full, it stands −60 °C. | Keep it charged in cold biomes. |
| **Heat** above 55 °C, from a short or hard use, sheds the plates. | A fuse, and more batteries in the bank. |
| **Plates worn out**, for whatever reason. | Right-click with 2 zinc ingots, or lead ones if you have them, for new plates. They start out empty. |

Goggles tell you when any of this happens. Sneak to see its water, temperature and what it still holds.

## What to know

- A new battery is half charged. Charge, water and wear stay with the item when you break it.
- To charge it from the sun, put a [Solar Charger](item:voltaic:solar_charger) between it and the panels.
- For AC, put an [Inverter](item:voltaic:inverter) behind it.
- A comparator reads the charge, from 0 to 15.
- It pushes **700 amps** into a short. Put a [Fuse Box](item:voltaic:fuse_box) or a [Circuit Breaker](item:voltaic:circuit_breaker) right at its + terminal.
- Can't look after it? The [Nickel-Iron Battery](item:voltaic:nickel_iron_battery) forgives everything.
