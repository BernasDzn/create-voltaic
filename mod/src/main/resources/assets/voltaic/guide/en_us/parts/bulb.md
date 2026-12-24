---
part: BULB
order: 3
summary: A small filament lamp. Its value is its voltage.
tags: lamp, light, filament, miniature
see: parts/led, machines/lamp
---
It lights either way round and on AC. Cold, its filament has a small part of its hot resistance, so it takes a surge at switch-on. Something that can only give a few milliamps never gets it warm.

```demo
supply: 12
part: T 1,1 down 100
part: LB 3,2 down 12
trace: 0,0 1,0 1,1
trace: 1,2 3,2
trace: 3,4 3,5 0,5
pin: VCC 0,0
pin: GND 0,5
slider: T1.set 0..1 = 0.5 | Dimmer
read: LB1.volts | Lamp, V
read: LB1.amps | Lamp current, A
goal: Bring it to full brightness | LB1.glow > 0.9
solve: T1.set=0 wait=2
caption: A potentiometer as a dimmer.
```

Well above its rating the filament burns through. It wears faster the harder it is run.
