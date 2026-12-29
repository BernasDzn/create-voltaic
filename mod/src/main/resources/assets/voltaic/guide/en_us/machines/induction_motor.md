---
item: induction_motor
block: induction_motor[facing=south]
group: motion
order: 2
summary: A plain, sturdy AC motor. Holds just under 128 RPM at 50 Hz, whatever the load.
tags: motor, squirrel cage, slip, stall, starting current, asynchronous
see: machines/three_phase_motor, power/transformer, power/capacitor_bank, machines/dc_motor
terminals:
  +: 240 V AC. Red cap.
  -: The other side of the AC. Blue cap.
  earth: The iron frame.
---
Nothing touches its rotor: the field of the winding sweeps past and drags it along. It always turns a little slower than the field, and that **slip** is what makes its torque. More load, more [slip](term:slip).

- 6 kVA in, 4.8 kW at the shaft.
- Its speed comes from the **frequency**, not the voltage. Slow the alternator and every induction motor on the line slows with it.
- It draws five or six times its running current for a few seconds while it starts.
- For any speed you like, take a [Three-Phase Motor](item:voltaic:three_phase_motor) with a [Motor Drive](item:voltaic:motor_drive).
- Past two and a half times its rated load it stalls, and then draws starting current until something gives.

```rig
block: ac creative_ac_source[face=floor,facing=south] 0 0 0 voltage_rms=240
block: sw knife_switch[facing=east] 2 0 0
block: m induction_motor[facing=south] 4 0 0 load=0.5
block: shaft create:cogwheel[axis=z] 4 0 1
wire: ac.+ sw.line
wire: sw.load m.+
wire: m.- ac.-
spin: shaft = m.rpm
toggle: sw.closed | Supply
slider: m.load 0..3 = 0.5 | Load on the shaft
slider: ac.frequency 20..60 = 50 | Frequency, Hz
read: m.rpm | Speed
read: m.amps | Current
read: m.slip | Slip, %
plot: m.amps | Current, A
span: 6
goal: Start it and stall it | sw.closed > 0 and m.rpm < 10 and m.load > 2
solve: sw.closed=1 wait=8
solve: m.load=3 wait=6
caption: The spike when it starts is what trips breakers that are set too low.
```

Its magnetising current makes the [power factor](guide:principles/power_factor) lag. With several of them on a line, a [Capacitor Bank](item:voltaic:capacitor_bank) pays for itself.
