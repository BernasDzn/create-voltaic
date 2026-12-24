---
title: Ones and zeros
group: boards
order: 3
icon: quad_nand_chip
summary: High and low instead of more and less. From here it goes all the way to a computer.
tags: logic, digital, gate, and, or, not, binary, computer
see: parts/quad_nand, parts/register, builds/voltaic4
---
On a logic board a wire is only ever **high** (near the supply) or **low** (near ground). A **gate** looks at its inputs and answers with one or the other. Two switches in a row light a lamp only if both are closed: that is an AND.

```demo
layout: logic/and_gate
goal: Make the output high | OUT1 > 4
solve: IN1=5 IN2=5 wait=0.2
read: OUT1 | Output, V
caption: Click the inputs. This AND gate is built from single transistors.
```

| Gate | Its output is high when |
|---|---|
| AND | both inputs are high |
| OR | at least one is |
| NOT | its input is low |
| XOR | the two differ |
| NAND, NOR | the opposite of AND, of OR |

You needn't build them from transistors each time. A [quad NAND](guide:parts/quad_nand) has four on one chip.

- Gates with a loop back can **remember**: that is a [flip-flop](guide:parts/dual_flip_flop).
- Flip-flops in a row can **count**: a [counter](guide:parts/counter_4bit).
- Gates in the right order can **add**: an [adder](guide:parts/adder).
- An adder, some memory and a [clock](term:clock) are a [computer](guide:builds/voltaic4).
