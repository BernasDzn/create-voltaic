---
part: COIL
order: 1
summary: A coil with a slider. Together with a capacitor it picks one frequency out of all of them.
tags: inductor, tuning, slider, variometer, resonance, loading coil
see: parts/varcap, parts/inductor, principles/resonance
---
Its value is the inductance with the slider all the way up; down, it is a twentieth of that.

**Hold right-click on it and drag**, on the placed board, to move the slider. Drag slowly to move it a hair (a thousandth of the way), or scroll while you hold. The more coil, the lower the frequency.

```demo
supply: 5
part: TC 2,0 down 350u
part: VC 5,0 down 500p
part: R 8,0 down 100k
trace: 0,0 2,0
trace: 2,0 5,0
trace: 5,0 8,0
trace: 8,1 8,3 9,3
trace: 8,2 5,2
trace: 5,2 2,2
trace: 2,2 2,3 0,3
pin: AERIAL 0,0
pin: EARTH 0,3
pin: GND 9,3
station: 800k 100m
slider: TC1.set 0..1 = 0.6 | Slider
slider: VC1.set 0..1 = 0.3 | Capacitor
read: tuned | Tuned to
read: TC1.carrier | Carrier on the coil, V
goal: Tune in the station at 800 kHz | TC1.carrier > 1
solve: TC1.set=0.22 wait=0.1
solve: TC1.set=0.24 wait=0.1
solve: TC1.set=0.26 wait=0.1
solve: TC1.set=0.28 wait=0.1
caption: A real station is on this page's aerial. Move the slider until the coil and the capacitor ring with it.
```

In a transmitter the same coil goes [in series](term:series) with the aerial as a **loading coil**: it makes a short wire act long enough to take power. Turn it until the [RF ammeter](guide:parts/rf_ammeter) reads highest.
