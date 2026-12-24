---
part: TIMER
summary: The timer chip: a resistor and a capacitor set how long, and it blinks, delays or pulses.
tags: 555, 7555, oscillator, blinker, delay, pulse, astable, monostable, clock
leads:
  VCC: Supply, 3 to 18 V.
  GND: Ground.
  TRIG: Below a third of VCC it turns OUT on.
  THR: Above two thirds of VCC it turns OUT off.
  DIS: Pulled to ground while OUT is low, to empty the capacitor.
  OUT: The output. Good for 100 mA either way.
  /RST: Low forces OUT low. Tie it to VCC when you don't need it.
  CTRL: The two-thirds point itself. 10 nF to ground keeps it quiet, or push it to change the timing.
---
Inside are two comparators and a latch. When **TRIG** falls below a third of the supply, OUT goes high and the discharge switch lets go. When **THR** climbs past two thirds, OUT goes low and DIS pulls the capacitor down. Everything it does follows from that.

## Blinking

Join TRIG and THR to the capacitor, and it swings between a third and two thirds for ever.

```demo
supply: 9
part: timer 4,2 right
part: R 4,0 down 10k
part: R 5,1 right 47k
part: EL 3,4 down 10u
part: C 3,3 left 10n
part: R 6,6 left 470
part: E 4,6 left 1
part: J 8,5 up 5
trace: 5,1 5,2
trace: 4,1 5,1
trace: 3,3 7,3 7,2
trace: 3,4 5,4 5,5
trace: 9,4 5,4
trace: 6,1 8,1 8,4
trace: 6,2 6,1
trace: 6,6 6,5
trace: 9,6 6,6
trace: 3,5 4,5
trace: 3,6 3,5
trace: 2,6 3,6
trace: 2,3 2,6
trace: 4,0 8,0
trace: 8,5 7,5
trace: 3,0 4,0
trace: 4,2 3,2 3,0
trace: 4,6 5,6
pin: VCC 3,0
pin: GND 2,6
pin: OUT 9,6
pin: OUT 9,4 CAP
slider: R2.value 10k..470k log = 47k | R2, Ω
slider: EL1.value 1u..47u log = 10u | Capacitor, F
plot: OUT1 | Output, V
plot: CAP | Capacitor, V
span: 4
goal: Make it blink ten times a second | R2.value * EL1.value < 0.11
solve: R2.value=10k wait=1
caption: The capacitor climbs through both resistors and falls through R2 alone.
```

- High for 0.69 × (R1 + R2) × C
- Low for 0.69 × R2 × C

## One pulse

For a single pulse of 1.1 × R × C, join DIS and THR to the capacitor, charge it through one resistor R, and hold TRIG high through 10 kΩ. A [button](guide:parts/button) from TRIG to ground starts it, and it finishes on time however short the press.

## Good to know

This is the CMOS kind: it draws next to nothing, runs from 3 V, and its output reaches both rails. The [4060](guide:parts/oscillator_counter) does longer times with a smaller capacitor.

## What kills it

More than 18 V, or VCC and GND the wrong way round.
