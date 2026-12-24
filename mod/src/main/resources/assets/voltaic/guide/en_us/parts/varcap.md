---
part: VARCAP
order: 2
summary: Turning plates. The tuning dial of a radio.
tags: variable capacitor, tuning, dial, condenser, resonance
see: parts/coil, parts/capacitor, principles/resonance
---
Its value is the capacitance with the plates fully meshed; open, it is a twentieth of that. Work it like the [Tuning Coil](guide:parts/coil): hold right-click on it and drag, slowly for a thousandth of the dial at a time.

```curve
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
station: 550k 100m
station: 950k 60m
x: VC1.set 0..1 | Dial
y: VC1.carrier | Carrier on the dial, V
steps: 80
settle: 0.02
caption: Two stations on the air, one sweep of the dial. Turning the plates out goes up in frequency.
```

The aerial counts as well. Its own capacitance sits across the tuned circuit, so a longer wire shifts the whole dial down.
