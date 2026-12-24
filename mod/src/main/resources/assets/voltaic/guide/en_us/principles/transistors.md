---
title: How a transistor switches
group: signals
order: 1
icon: npn_transistor
summary: A small signal works a large one. As a switch it is fully on or fully off, as an amplifier it is somewhere between.
tags: transistor, mosfet, bjt, amplifier, switch, saturation, gate, base
see: parts/nmos, parts/npn, parts/triode, principles/feedback
---
Two families, one idea:

| | Worked by | On at | Good for |
|---|---|---|---|
| [MOSFET](guide:parts/nmos) | **voltage** on the gate, no current | a few volts | switching, logic |
| [Bipolar](guide:parts/npn) | **current** into the base | 0.65 V | amplifying, small loads |
| [Valve](guide:parts/triode) | negative voltage on the grid | conducts until held back | high voltages, radio |

```demo
supply: 9
part: R 5,1 down 1k
part: Q 5,5 right 100
part: R 2,5 right 47k
trace: 5,0 5,1
trace: 5,4 5,2
trace: 5,3 8,3
trace: 2,5 0,5
trace: 4,5 3,5
trace: 1,7 5,7 5,6
pin: VCC 5,0
pin: GND 1,7
pin: IN 0,5
pin: OUT 8,3
slider: IN1 0..9 = 0 | Input, V
read: OUT1 | Output, V
read: OUT1 * R1.amps * 1000 | Heat in the transistor, mW
goal: Find the setting where the transistor gets hottest | OUT1 * R1.amps > 0.0195
solve: IN1=2.7 wait=0.1
caption: Fully off or fully on, the transistor stays cool. In between it takes half the voltage and half the current, and gets hot.
```

**As a switch**, go quickly from one end to the other and don't stop between. Fully on there is current but no voltage across it; fully off, voltage but no current. Either way hardly any watts.

**As an amplifier**, sit it halfway on purpose. A tenth of a volt at the input then swings the output by volts, up and down, upside down.

```curve
supply: 9
part: R 5,1 down 1k
part: Q 5,5 right 100
part: R 2,5 right 47k
trace: 5,0 5,1
trace: 5,4 5,2
trace: 5,3 8,3
trace: 2,5 0,5
trace: 4,5 3,5
trace: 1,7 5,7 5,6
pin: VCC 5,0
pin: GND 1,7
pin: IN 0,5
pin: OUT 8,3
x: IN1 0..9 | Input, V
y: OUT1 | Output, V
steps: 45
settle: 0.001
caption: Flat, steep, flat. A switch lives on the flats, an amplifier on the slope.
```
