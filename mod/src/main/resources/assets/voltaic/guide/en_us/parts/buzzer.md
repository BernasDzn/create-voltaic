---
part: BUZZER
order: 9
summary: A coil that keeps interrupting itself. Put its voltage on it and it buzzes.
tags: sound, alarm, bell, beep
see: parts/speaker, parts/relay
---
The coil pulls a diaphragm, the diaphragm opens the coil's own contact, it springs back, and so on, about 470 times a second. You hear it on the placed board. Its value is its voltage: lower is softer, and below about half it says nothing.

```demo
supply: 12
part: S 1,0 right
part: BZ 3,1 down 12
trace: 0,0 1,0
trace: 2,0 3,0 3,1
trace: 3,3 3,4 0,4
pin: VCC 0,0
pin: GND 0,4
toggle: S1 | Switch
plot: BZ1.amps | Current, A
speed: 0.01
span: 0.02
warm: 0.05
caption: Slowed down a hundred times: you can see each time the contact opens.
```

It interrupts a coil all day long, so its supply line gets spikes. A capacitor beside it keeps them off the rest of the board.
