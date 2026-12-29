---
item: three_phase_motor
block: three_phase_motor[facing=south]
group: motion
order: 3
summary: Twice the power of the single-phase motor in the same block. Starts smoothly, runs either way.
tags: motor, asynchronous, squirrel cage, rotating field, slip, three phase
see: machines/motor_drive, machines/induction_motor, bench/three_phase_source
terminals:
  l1: First line, red. 240 V between any two lines.
  l2: Second line, yellow.
  l3: Third line, white.
  earth: The iron frame.
---
Three windings, each a third of a turn from the next, fed by three waves, each a third of a period behind the last. Together they make one field that goes round and round, and the rotor runs after it. The single-phase motor has to make do with a field that only swings to and fro.

- 12 kVA in, **9.6 kW** at the shaft: 9600 SU at 128 RPM.
- 128 RPM at 50 Hz, less a few percent of [slip](term:slip).
- Change any two lines and it runs **the other way**.
- With one line missing its field stands still, and so does the motor.

```rig
block: ac creative_three_phase_source[face=floor,facing=south] 0 0 0 line_voltage=240
block: m three_phase_motor[facing=south] 3 0 0 load=0.5
block: shaft create:cogwheel[axis=z] 3 0 1
wire: ac.l1 m.l1
wire: ac.l2 m.l2
wire: ac.l3 m.l3
spin: shaft = m.rpm
slider: ac.frequency 10..60 = 50 | Frequency, Hz
slider: m.load 0..3 = 0.5 | Load on the shaft
read: m.rpm | Speed
read: m.amps | In each line, A
read: m.slip | Slip, %
plot: m.amps | In each line, A
span: 4
caption: Straight on a line it draws five times its running current until it is up to speed.
```

In survival its three phases come from a [Motor Drive](item:voltaic:motor_drive), which also starts it gently and gives it any speed you like.
