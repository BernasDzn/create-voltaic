---
part: DISPLAY
order: 8
summary: Counts pulses and shows the digit, 0 to 9. Remembers it without power.
tags: digit, counter, stepper, number, seven-segment
leads:
  +: The step coil. One step when the pulse ends.
  -: Common to both coils.
  RST: The reset coil. A pulse here brings back 0.
see: parts/decade_counter, parts/seven_segment
---
A drum with the ten digits, a ratchet and two coils. Its value is the coils' voltage. No logic, no code: a button is enough.

```demo
supply: 12
part: B 1,1 right
part: B 1,2 right
part: DM 4,2 right 12
trace: 0,1 1,1
trace: 0,1 0,2 1,2
trace: 2,1 3,1
trace: 2,2 3,2
trace: 3,3 3,4 0,4
pin: VCC 0,1
pin: GND 0,4
read: DM1.digit | Digit
goal: Count to 1 | DM1.digit > 0
solve: B1=1 wait=0.3
solve: B1=0 wait=0.3
caption: The upper button counts, the lower one resets.
```

It keeps its count when you leave and come back. For fast counting use a [Decade Counter](guide:parts/decade_counter) and a [Seven-Segment Display](guide:parts/seven_segment).
