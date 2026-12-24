---
part: ADDER
order: 5
summary: Adds two four-bit numbers.
tags: sum, carry, arithmetic, binary, chip, logic
leads:
  A1: First number's ones. A2, A3 and A4 count 2, 4 and 8.
  B1: Second number's ones; B2 to B4 as for A.
  CIN: Carry in from the digits below. To ground when there are none.
  S1: The sum's ones; S2 to S4 count 2, 4 and 8.
  COUT: Carry out: 16.
  VCC: Supply, 3 to 15 V.
  GND: Ground.
see: parts/mux, parts/register, parts/magnitude_comparator, builds/voltaic4
---
Four full adders, 28 transistors each, one handing its carry to the next, exactly as you add on paper.

```demo
supply: 5
part: AD 0,5 right
part: RN 0,2 right 330
part: E 1,4 up 2
part: E 2,4 up 3
part: E 3,4 up 3
part: E 4,4 up 3
part: E 5,4 up 3
trace: 0,4 0,5
trace: 1,5 1,4
trace: 2,5 2,4
trace: 3,4 3,5
trace: 4,5 4,4
trace: 5,4 5,5
trace: 1,2 1,3
trace: 2,2 2,3
trace: 3,2 3,3
trace: 4,3 4,2
trace: 5,3 5,2
trace: 9,8 7,8
trace: 7,8 7,6 6,6 6,5
trace: 6,5 6,3 9,3 9,1 0,1 0,2
trace: 0,8 0,10
trace: 1,10 1,8
trace: 2,10 2,8
trace: 3,8 3,10
trace: 4,10 4,8
trace: 5,10 5,8
trace: 6,10 6,8
trace: 9,4 7,4 7,5
pin: VCC 0,4
pin: GND 9,8
pin: IN 0,10 A1
pin: IN 1,10 B1
pin: IN 2,10 A2
pin: IN 3,10 B2
pin: IN 4,10 A3
pin: IN 5,10 B3
pin: IN 6,10 A4
pin: IN 9,4 B4
goal: Add 5 and 6 | A1 > 4 and A2 < 1 and A3 > 4 and B1 < 1 and B2 > 4 and B3 > 4 and E2.glow > 0.2 and E3.glow < 0.05 and E4.glow > 0.2 and E5.glow > 0.2
solve: A1=5 A3=5 B2=5 B3=5 wait=0.2
caption: Click the inputs. The green lights read 8, 4, 2, 1 from the left, and the yellow one is the carry: 16.
```

- **More bits:** COUT into the next one's CIN.
- **Subtract:** turn every B round with a [quad XOR](guide:parts/quad_xor) and set CIN high.
- **Count:** its sums into a [register](guide:parts/register), the register's outputs back to A, and a 1 on B. That is how the [Voltaic-4](guide:builds/voltaic4) steps through its program.
