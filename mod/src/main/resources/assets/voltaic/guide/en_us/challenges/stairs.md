---
title: Two switches, one light
group: think
order: 12
icon: slide_switch
summary: One lamp, a switch at each end of the stairs.
tags: challenge, stairs, two way, xor, exclusive or, changeover, switch
see: parts/slide_switch, parts/quad_xor, learn/logic
---
Upstairs or downstairs: throw **either** switch, whatever the other one says, and the light must change.

```challenge
id: stairs
```

- Two switches one after the other only light it when both are on. Two side by side only put it out when both are off. Neither will do.
- Try all four positions, a second or so each. Take a round: one switch, then the other, then the first again.
- The switches can be [Knife Switches](item:voltaic:knife_switch), or [Slide](guide:parts/slide_switch) and [Toggle Switches](guide:parts/switch) on a board.
- A slide switch sends its middle lead to one of **two** ways. What happens if both switches do that to the same two wires?
- Or ask a logic chip. "One or the other, not both" is a gate of its own: [XOR](guide:parts/quad_xor).

## ? Show me one that works

```demo
supply: 12
part: SL 3,4 up
part: SL 7,4 up
part: R 9,3 right 1k
part: E 12,3 down 2
trace: 1,3 3,3
trace: 3,4 3,5 7,5 7,4
trace: 3,2 3,1 7,1 7,2
trace: 7,3 9,3
trace: 10,3 12,3
trace: 12,4 12,7 1,7
pin: VCC 1,3
pin: GND 1,7
toggle: SL1.set | Downstairs
toggle: SL2.set | Upstairs
read: E1.amps | LED, A
goal: Put it out with one switch, and light it with the other | E1.amps > 0.005 and SL1.set > 0.5
solve: SL1.set=1 wait=0.3
solve: SL2.set=1 wait=0.3
caption: Two wires run between the switches. The light is on when both choose the same one. Electricians have wired stairs like this for more than a century.
```
