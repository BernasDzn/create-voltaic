---
part: SWITCH
order: 1
summary: Stays where you put it. Work it by hand on the placed board.
tags: toggle, on, off
see: parts/button, parts/slide_switch
---
**Right-click it** on the placed board with an empty hand, or click it on the drafting table while the circuit runs.

```demo
supply: 5
part: S 1,0 right
part: R 3,0 right 150
part: E 5,1 down 3
trace: 0,0 1,0
trace: 2,0 3,0
trace: 4,0 5,0 5,1
trace: 5,2 5,3 0,3
pin: VCC 0,0
pin: GND 0,3
toggle: S1 | Switch
read: E1.amps | LED current, A
caption: Click the switch on the board, or the button.
```

To feed a logic input, put the switch from VCC to the input and a **pull-down** of 10 to 100 kΩ from the input to ground. The input is then low when the switch is open, instead of nothing in particular.
