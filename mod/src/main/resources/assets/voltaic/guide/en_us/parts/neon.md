---
part: NEON
order: 4
summary: Dark until it strikes, then glows orange and stays lit. Blinks by itself with two more parts.
tags: glow, neon, lamp, strike, oscillator, relaxation
see: parts/thyratron, parts/regulator
---
Below its **strike voltage**, its value, it is an open circuit. Once struck it holds on down to about two thirds of that. That gap between striking and going out is what makes it useful.

It has no resistance of its own to speak of once lit, so give it a resistor.

```demo
supply: 150
part: R 1,0 right 1M
part: C 3,1 down 1u
part: NE 5,1 down 90
trace: 0,0 1,0
trace: 2,0 7,0
trace: 3,0 3,1
trace: 5,0 5,1
trace: 3,2 3,4 0,4
trace: 5,2 5,4 3,4
pin: VCC 0,0
pin: GND 0,4
pin: OUT 7,0
slider: R1.value 200k..5M log = 1M | Resistor, Ω
plot: OUT1 | Capacitor, V
span: 6
caption: The capacitor fills through the resistor, the neon strikes and empties it, and it starts again.
```
