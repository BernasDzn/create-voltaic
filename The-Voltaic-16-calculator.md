[Machines to print](Machines-to-print) › Reckoning and games

**A desk calculator of four digits that adds, subtracts, multiplies and divides, built from 38 boards.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voltaic16-10.png" alt="The Voltaic-16 calculator, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voltaic16-10-b.png" alt="The Voltaic-16 calculator, opened">

</details>

The [Voltaic-4](The-Voltaic-4-computer) counts. This one reckons: numbers to 9999, below zero too, and a division gives its remainder.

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
- The four lamps by the keys say which sum it is on, and BUSY that it is working. It takes no keys while BUSY is lit: about half a second after a sign, ten or more in a long multiplication. Hold the next key down and it goes in as soon as the lamp is out.

## Its clock

The knob under the name sets how fast it works, from one to five and a half beats a second. Hold right-click on it and drag. It comes at full speed, and the yellow lamp beside it blinks with each beat.

Turn it down to watch a sum go round: the digits march through RESULT and REMAINDER one place at a time. `5 - 7` takes ten beats, which is two seconds at full speed and nine at the slowest. The answer is right at any setting, and you may turn the knob in the middle of a sum.

It goes no faster because a signal needs a tick, a twentieth of a second, for each wire from board to board. In a long sum a carry crosses five boards before the next step may look at it.

## How it reckons

Three registers of four digits, four bits to a digit: **A** holds the result, **X** what you type, **Q** the multiplier and later the quotient. A and Q stand in a ring that shifts left one digit at a time. One adder does everything.

- **Adding** decimal digits in a binary adder takes a trick. Each digit of X goes in six too large, so that the sixteens carry just when the tens should. A digit that gave no carry comes out six too large, and a [PROM](16x8-PROM-VT7416) behind the adder takes the six off again.
- **Subtracting** is adding the digit's opposite, 15 − X, and one more.
- **Multiplying** moves A into Q, then for each of its digits adds X that many times and shifts.
- **Dividing** shifts a digit back into A and takes X away for as long as it goes in. How often it went is the next digit of the answer.

A program of sixteen steps in two more PROMs says which of these happens when. Each beat of the clock is one step.

## Inside

| Boards | Do |
|---|---|
| 12 digits, 3 signs, 1 status | the front |
| 4 key boards, keyboard | turn a key into a number, once for each press |
| 2 entry boards, 2 operand boards | X, and X made ready for the adder |
| 2 adders, 2 result registers | the sum, and A |
| quotient, multiplier | Q, and its counting |
| clock, operator, sequencer, driver, sign, zero, error | the program, its pace, and what is wrong |

325 parts and 345 wires. 51 of the parts are logic chips, 10 are PROMs, and each of them is made of transistors.

## See also

| | |
|---|---|
| **[The Voltaic-4 computer](The-Voltaic-4-computer)** | Four boards make a four-bit computer that you can program with sixteen bytes. |
| **[4-bit adder (VT4283)](4-bit-adder-VT4283)** | Adds two four-bit numbers. |
| **[16x8 PROM (VT7416)](16x8-PROM-VT7416)** | Sixteen bytes that you write in the drafting table. Set an address, read a byte. |
| **[4-bit register (VT4173)](4-bit-register-VT4173)** | Four bits of memory that take a new value only when told. |
