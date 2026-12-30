---
item: inverter
block: inverter[facing=south,lamp=on]
group: convert
order: 3
summary: Turns DC into 240 V AC, 10 kVA, and charges the battery back from the AC when you ask it to.
tags: ac, dc, converter, battery backup, grid, charger, igbt, mains, frequency, blackout
see: power/battery, power/solar_charger, power/alternator, power/rectifier, machines/motor_drive
terminals:
  dc+: DC in, 100 to 2500 V. On the reader's left, red.
  dc-: DC in, the return.
  ac_a: AC out, 240 V. On the reader's right.
  ac_b: AC out, the other side.
  earth: The steel cabinet.
---
The way from a battery to everything that wants AC: transformers, long lines, induction motors. Inside, transistors switch the DC on and off thousands of times a second, for a little longer or a little shorter each time, and the coil on the roof smooths that into a sine wave.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: inv inverter[facing=south] 2 0 0
block: sw knife_switch[facing=east] 4 0 0
block: m induction_motor[facing=south] 6 0 0 load=0.6
wire: bat.+ inv.dc+ heavy
wire: bat.- inv.dc- heavy
wire: inv.ac_a sw.line medium
wire: sw.load m.+ medium
wire: m.- inv.ac_b medium
toggle: sw.closed | Motor
slider: inv.setting 45..65 = 50 | Frequency, Hz
slider: m.load 0..1.5 = 0.6 | Load on the motor
read: inv.out.volts | AC side, V
read: inv.hz | Frequency, Hz
read: inv.amps | From the battery, A
read: m.rpm | Motor
plot: inv.out.amps | AC side, A
span: 6
warm: 5
goal: Run the motor from the battery | m.rpm > 110
solve: sw.closed=1 wait=6
caption: The motor's starting current would trip a small breaker. The inverter holds it at two and a half times its rating.
```

## It shares the work

Wire several inverters, or an inverter and an [Alternator](item:voltaic:alternator), to the same line. An inverter first watches the line and gets in step with it, which takes a second or two, and only then joins. No synchroscope needed.

From then on they share the load by themselves. Each lets its frequency sink a little as its load grows, 4 % at full load, and so does the governor of an alternator. Whoever does too little is ahead of the others and takes over more. That is why a loaded line stands at 48 or 49 Hz and not at 50.

## It charges, too

The **right knob** sets the frequency it would have without a load. Hold right-click on it and drag.

- **At the line's frequency or above** it gives power.
- **Below it**, it takes power out of the line and charges the battery. Three or four hertz are enough for as much as the battery takes.

The **left knob** sets the volts it stops charging at, for every 120 V battery in series: 132 V holds a lead-acid battery full for good, 144 V suits a [nickel-iron one](guide:power/nickel_iron_battery).

```rig
block: ac creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=240
block: inv inverter[facing=south] 2 0 0
block: bat lead_acid_battery[facing=south] 4 0 0 charge=40
wire: ac.+ inv.ac_a medium
wire: ac.- inv.ac_b medium
wire: inv.dc+ bat.+ heavy
wire: inv.dc- bat.- heavy
slider: inv.setting 45..55 = 50 | Its frequency, Hz
read: inv.hz | The line, Hz
read: inv.out.watts | Into the line, W
read: -bat.amps | Into the battery, A
read: bat.charge | Charge, %
plot: -bat.amps -60..60 | Into the battery, A
warm: 4
span: 8
goal: Charge the battery from the line | bat.amps < -20
solve: inv.setting=47 wait=6
caption: Turn the knob below and above the line's 50 Hz and watch the battery fill and empty.
```

So a battery room with an inverter takes over by itself when the water wheel stops, and one Redstone Link or a hand on the knob turns it back into a charger.

## When it stops

A **redstone signal** switches it off. It also switches itself off, with a red lamp, and tries again after a few seconds:

| Window | What happened | What to do |
|---|---|---|
| `OL` | A short, or far too much load for a second. | Look for the short. |
| `HOT` | More than its rating for a long time. | Less load, or a second inverter beside it. |
| `LO` | The battery or the wires couldn't keep up. | More batteries, thicker wires. |
| `HI` | More than 2500 V on the DC side. | Fewer volts. |

Full load draws about 85 amps from a single 120 V battery: that wants [heavy wire](guide:wiring/wire), and it empties the battery in half an hour. Two batteries in series need only half the current.

A comparator reads its load: 15 is full.

Unlike the [Rectifier](item:voltaic:rectifier), which passes the AC's peaks on just as they come, it makes the DC side's volts itself, so it charges the battery from a weak line as well as from a strong one.
