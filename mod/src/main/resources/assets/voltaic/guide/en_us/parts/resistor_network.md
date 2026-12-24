---
part: RESISTOR_NETWORK
summary: Eight equal resistors in one strip, with one end of each joined at COM.
tags: resistor, array, pull-up, pull-down, sip, led
leads:
  COM: The end all eight share. The dot marks it.
  1: The free end of the first resistor; 2 to 8 follow along the strip.
---
Eight lamps need eight resistors, and so do eight pull-ups. This is one part that does either, in a row nine points long.

Its value is that of **each** resistor, not of the lot.

```demo
supply: 5
part: RN 1,5 right 330
part: E 2,3 down 1
part: E 3,3 down 2
part: E 4,3 down 3
part: E 5,3 down 4
trace: 0,0 5,0 5,3
trace: 2,4 2,5
trace: 3,4 3,5
trace: 0,1 4,1 4,3
trace: 0,3 2,3
trace: 0,5 1,5
trace: 5,4 5,5
trace: 4,4 4,5
trace: 0,2 3,2 3,3
pin: IN 0,3
pin: IN 0,2
pin: IN 0,1
pin: IN 0,0
pin: GND 0,5
drive: IN1 = 5
read: E1.amps | Red LED, A
read: E4.amps | Blue LED, A
caption: Click an input to light its LED. All four share one strip, with COM on ground.
```

## Wiring it

- **For LEDs:** COM to ground, each LED's [cathode](term:cathode) to a lead of its own.
- **As pull-ups:** COM to VCC, each lead to a line that something else pulls down: a [button](guide:parts/button), a [comparator](guide:parts/comparator_dual), a [decoder](guide:parts/decoder_3to8).
- **As pull-downs:** the same with COM on ground, so open inputs read low.

Leads you don't use can stay empty.
