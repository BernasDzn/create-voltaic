---
title: The Voltaic-16 calculator
group: sums
order: 1
icon: prom_chip
summary: A desk calculator of four digits that adds, subtracts, multiplies and divides, built from 37 boards.
tags: calculator, computer, arithmetic, add, subtract, multiply, divide, sixteen bit, decimal, cpu, adder, prom, microprogram, sum, maths
see: builds/voltaic4, parts/adder, parts/prom, parts/register
---
```machine
file: voltaic16
```

The [Voltaic-4](guide:builds/voltaic4) counts. This one reckons: numbers to 9999, below zero too, and a division gives its remainder.

## Use it

1. Lever down. The three rows light up.
2. Type a number, press a sign, type the other number, press **=**.

| Row | Shows |
|---|---|
| ENTRY | what you are typing |
| RESULT | the answer; the − lamp lights below zero |
| REMAINDER | what a division leaves over |

- `12 + 34 =` gives 46. `5 - 7 =` gives 2 with the minus lamp lit. `99 / 7 =` gives 14, remainder 1.
- Press another sign instead of **=** and it goes on with the answer: `12 + 34 x 2 =` is 92.
- **C** starts over. It is also the way out of an error: an answer over 9999, or a division by nothing.
- The four lamps by the keys say which sum it is on, and BUSY that it is working. It takes no keys while BUSY is lit: about a second after a sign, ten or more in a long multiplication. Hold the next key down and it goes in as soon as the lamp is out.

## How it reckons

Three registers of four digits, four bits to a digit: **A** holds the result, **X** what you type, **Q** the multiplier and later the quotient. A and Q stand in a ring that shifts left one digit at a time. One adder does everything.

- **Adding** decimal digits in a binary adder takes a trick. Each digit of X goes in six too large, so that the sixteens carry just when the tens should. A digit that gave no carry comes out six too large, and a [PROM](guide:parts/prom) behind the adder takes the six off again.
- **Subtracting** is adding the digit's opposite, 15 − X, and one more.
- **Multiplying** moves A into Q, then for each of its digits adds X that many times and shifts.
- **Dividing** shifts a digit back into A and takes X away for as long as it goes in. How often it went is the next digit of the answer.

A program of sixteen steps in two more PROMs says which of these happens when.

## Inside

| Boards | Do |
|---|---|
| 12 digits, 3 signs, 1 status | the front |
| 4 key boards, keyboard, digits | turn a key into a number, once for each press |
| entry register, 2 operand boards | X, and X made ready for the adder |
| 2 adders, 2 result registers | the sum, and A |
| quotient, multiplier | Q, and its counting |
| operator, sequencer, driver, sign, beat | the program, its clock, and what is wrong |

303 parts and 335 wires. 48 of the parts are logic chips, 10 are PROMs, and each of them is made of transistors.
