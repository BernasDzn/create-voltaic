---
part: OPAMP_JFET
summary: Two fast op-amps whose inputs draw next to no current.
tags: 072, tl072, operational amplifier, audio, integrator, high impedance
leads:
  V+: Positive supply.
  V-: Negative supply; ground will do if the inputs stay well above it.
  1IN+: First amplifier's + input. The other amplifier's leads start with 2.
  1IN-: First amplifier's - input.
  1OUT: First amplifier's output.
---
[JFETs](guide:parts/jfet) at the inputs take picoamps, and the output runs ten times faster than an ordinary op-amp's. That makes it the one for sound, for sensors behind megohms, and for circuits that keep a charge on a capacitor.

```demo
supply: 12
part: opamp_jfet 4,0 right
part: R 1,3 down 10k
part: C 2,4 up 10n
part: R 3,4 up 1M
trace: 3,4 5,4 5,3
trace: 2,4 3,4
trace: 1,4 2,4
trace: 3,0 4,0
trace: 0,5 7,5 7,3
trace: 8,5 8,2 6,2 6,3
trace: 0,3 1,3
trace: 3,3 4,3
trace: 2,3 3,3
trace: 8,1 4,1 4,3
pin: VCC 3,0
pin: GND 8,5
pin: IN 0,3
pin: IN 0,5 MINUS
pin: OUT 8,1
wave: IN1 square 500 1
drive: MINUS = -12
slider: C1.value 4.7n..47n log = 10n | Capacitor, F
plot: IN1 | In, V
plot: OUT1 | Out, V
speed: 0.002
span: 0.006
warm: 0.05
caption: An integrator. A square wave goes in and a triangle comes out, because the capacitor fills at a steady rate.
```

## Wiring it

Give it a split supply, or lift the signal to the middle of a single one (see the [quad op-amp](guide:parts/opamp_quad)). It can't work with its inputs near V-.

> [!WARNING]
> When an input comes within a couple of volts of V-, the output snaps to the **wrong** end. Old hands know this one well.
