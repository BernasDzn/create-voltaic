---
part: TRIAC
summary: A switch for AC: a gate pulse turns it on until the end of the half cycle, both ways.
tags: thyristor, ac, dimmer, lamp, phase control, gate
leads:
  G: Gate. A pulse either way, against MT1, fires it.
  MT2: Main terminal 2, to the load.
  MT1: Main terminal 1, the gate's reference.
---
Two [thyristors](guide:parts/scr) back to back with one gate. It switches a lamp on AC with a gate current of 10 mA, and lets go by itself each time the current passes zero.

Because it lets go, you can choose how late in each half cycle to fire it again. That is what a dimmer does.

```demo
supply: 12
part: LB 0,3 right 12
part: TA 4,3 up 10m
part: R 2,4 right 220
trace: 5,4 5,3
trace: 3,4 4,4
trace: 0,4 0,3
trace: 3,3 2,3
trace: 2,4 2,3
pin: IN 0,4
pin: GND 5,4
wave: IN1 sine 50 17
slider: R1.value 220..2k log = 220 | Gate resistor, Ω
plot: LB1.amps | Lamp current, A
read: LB1.glow | Lamp brightness
speed: 0.04
span: 0.08
goal: Dim the lamp without putting it out | LB1.glow < 0.6 and LB1.glow > 0.05
solve: R1.value=1.2k wait=1
caption: A bigger resistor makes the gate wait for more voltage, so the triac fires later. Watch the front of each hump go missing.
```

## Wiring it

Load between the AC and MT2, MT1 on the other AC line. The gate's current comes from MT2 through a resistor, or from an isolated drive.

## Good to know

A resistor alone can delay the firing by a quarter cycle at most, half brightness or so. Past that it doesn't fire at all, and the lamp goes out.

## What kills it

Heat past 8 W, about 8 A.
