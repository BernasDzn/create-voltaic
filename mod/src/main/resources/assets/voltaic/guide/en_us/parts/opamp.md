---
part: OPAMP
order: 1
summary: Two amplifiers that multiply the difference of their inputs by a very large number.
tags: amplifier, comparator, follower, feedback, vt358, dual, gain
leads:
  1OUT: First amplifier's output.
  1IN-: Its inverting input.
  1IN+: Its non-inverting input.
  GND: Ground, or the negative supply.
  2IN+: Second amplifier's non-inverting input.
  2IN-: Its inverting input.
  2OUT: Its output.
  VCC: Supply, 3 to 32 V.
see: parts/opamp_single, parts/opamp_quad, parts/comparator_dual, principles/feedback
---
By itself it is a **comparator**: whichever input is higher decides whether the output slams up or down. Feed the output back to the − input and it becomes precise: it does whatever it takes to keep its two inputs equal.

```demo
supply: 9
part: OA 3,3 right
part: R 3,8 right 10k
part: R 4,8 down 1k
trace: 3,6 3,8
trace: 4,6 4,8
trace: 4,9 4,10
trace: 1,10 6,10 6,6
trace: 5,6 5,8
trace: 3,6 1,6
trace: 3,3 1,3
pin: VCC 1,3
pin: GND 1,10
pin: IN 5,8
pin: OUT 1,6
drive: IN1 = 0.5
slider: IN1 0..2 = 0.5 | Input, V
slider: R1.value 1k..47k log = 10k | Feedback, Ω
read: OUT1 | Output, V
goal: Get 3 V out from 0.5 V in | IN1 > 0.45 and IN1 < 0.55 and OUT1 > 2.8 and OUT1 < 3.2
solve: R1.value=5k wait=0.2
caption: The output is the input times 1 + R1 / R2, until it runs out of supply.
```

## Three circuits to know

| Circuit | Wire it |
|---|---|
| **Follower** | output straight to IN−, signal on IN+. The same voltage, now with some strength behind it. |
| **Amplifier** | as above: times 1 + R1 / R2. |
| **Comparator** | signal on one input, a [potentiometer](guide:parts/pot) on the other, no feedback. A resistor of about 100 times the source's from the output back to IN+ stops it chattering at the threshold. |

## Good to know

- Its inputs work down to ground, but its output only gets within about a volt and a half of the supply.
- It is quick up to about 1 MHz divided by the [gain](term:gain).
- An output can give some 20 mA: an LED or a transistor, not a motor.

## What kills it

More than 32 V of supply, or half a watt.
