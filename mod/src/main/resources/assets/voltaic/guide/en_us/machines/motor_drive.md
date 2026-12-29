---
item: motor_drive
block: motor_drive[facing=south,lamp=on]
group: motion
order: 4
summary: Runs a three-phase motor at any speed, forward and backward, from DC. Brakes it back into the battery.
tags: vfd, frequency converter, inverter, speed control, variable speed, regenerative braking, reverse, igbt
see: machines/three_phase_motor, power/inverter, power/field_controller, builds/ward_leonard
terminals:
  dc+: DC in, 100 to 2500 V. On the reader's left, red.
  dc-: DC in, the return.
  l1: To the motor. On the reader's right, red.
  l2: To the motor, yellow.
  l3: To the motor, white.
  earth: The steel cabinet.
---
An AC motor turns as fast as its supply's frequency lets it. So this cabinet makes its own: three phases of whatever frequency you want, from standstill to 100 Hz, that is from 0 to **256 RPM**.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: dr motor_drive[facing=south] 2 0 0
block: m three_phase_motor[facing=south] 5 0 0 load=0.5
block: shaft create:cogwheel[axis=z] 5 0 1
wire: bat.+ dr.dc+ heavy
wire: bat.- dr.dc- heavy
wire: dr.l1 m.l1
wire: dr.l2 m.l2
wire: dr.l3 m.l3
spin: shaft = m.rpm
slider: dr.setting -256..256 = 0 | Speed, RPM
slider: m.load 0..1 = 0.5 | Load on the shaft
read: m.rpm | Motor
read: dr.hz | Frequency, Hz
read: dr.out.volts | Between lines, V
read: bat.amps | From the battery, A
plot: m.rpm -256..256 | Speed, RPM
span: 8
warm: 2
goal: Run it backward at half speed | m.rpm < -60 and m.rpm > -68
solve: dr.setting=-64 wait=5
caption: Volts and hertz rise together up to 50 Hz, so that the motor's iron stays just as magnetized at every speed.
```

Hold right-click on it and drag to set the speed. Stop is in the middle, backward to the left.

## What it gives you

- **Any speed from the motor itself.** No gearboxes and no speed controller, and the motor holds what you set, loaded or not. The drive feels the load in the current and makes up for the slip.
- **Full torque from a standstill**, without the starting current: it goes up in two seconds or so and never draws more than one and a half times its rating.
- **It brakes into the battery.** Turn it down and the turning mass drives the motor, which makes power, and the drive puts it back into the DC side. If nothing there takes it, a resistor in the cabinet burns it.
- **Backward** without a clutch or a gearshift.

Above 128 RPM the volts have nowhere left to go. The motor keeps its power, 9.6 kW, and its torque sinks as it goes faster.

## Redstone

- A signal **winds the speed down**, as on a [Field Controller](item:voltaic:field_controller): at 15 the motor stops, at 7 or 8 it runs at half speed.
- A signal on its **right side**, the one with the two arrows, turns the motor the other way. It slows down, stops and goes up again by itself.

So a lift needs a drive, one lever for up and down and one contact at each end that stops it. A comparator reads the load.

## Wiring it

Three wires to the motor, in any order: change two of them and it runs the other way. Several motors can hang on one drive and all run together, as long as they need no more than its 12 kVA. They must be three-phase ones: a plain [Induction Motor](item:voltaic:induction_motor) wants its 50 Hz.

It takes DC only. From an AC line, put a [Rectifier](item:voltaic:rectifier) before it. At full load it draws about 90 amps at 120 V, but only 23 from four batteries in series.

The window shows the motor's speed, or why it stopped: `OL` too much load, `HOT` too much for too long, `LO` a supply that can't keep up, `HI` too many volts. It tries again by itself.
