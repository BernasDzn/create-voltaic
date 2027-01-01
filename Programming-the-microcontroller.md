[Computers](Computers) › Using one

**Every word that the small programmable chip knows, with programs to copy.**

The [microcontroller](Microcontroller-VT430) is written in the same language as the big computer's [BASIC](BASIC), with words for its pins in place of those for a screen. A program is some lines, done from the top down:

```
' A light on pin 7 that blinks.
DO
  HIGH 7
  WAIT 8         ' sixteenths of a second
  LOW 7
  WAIT 8
LOOP
```

> **Tip:** Copy a program from here or from the game's guide. Ctrl+V puts it into the chip's window. Pointing at a word there says what it does.

Capitals or small letters make no difference. Everything behind a `'` is a note to yourself. Lines need no numbers.

## Pins

| Word | Does |
|---|---|
| `HIGH 7`, `LOW 7`, `FLIP 7` | puts pin 7 at the supply, at ground, or at the other of the two |
| `PIN(2)` | true while there are volts on pin 2 |
| `PIN(7) = A > 5` | high if it is so, low if not |
| `PINS(5 TO 8)` | four pins as one number: the first counts 1, then 2, 4 and 8. `PINS(5 TO 8) = 3` sets them all at once |
| `LEVEL(1)` | the volts on one of pins 1 to 4, in thousandths of the supply |
| `FREE 7` | lets go of a pin, so that something else can drive it |
| `SOUND 440, 4` | a tone of 440 Hz for 4 sixteenths of a second; without a length it goes on, until `SOUND 0` |

A pin is something to read until the program puts something on it.

## Time

| Word | Does |
|---|---|
| `WAIT 8` | sleeps for 8 sixteenths of a second: half a second |
| `WAIT 3 SECONDS` | what it says |
| `WAIT UNTIL PIN(2)` | sleeps until there are volts on pin 2 |
| `TIME` | sixteenths of a second since it started; after 16383, a quarter of an hour, it begins again at 0 |

## Again and again, and only if

| Word | Does |
|---|---|
| `DO` ... `LOOP` | what is between them, for ever. `DO WHILE A < 5` or `LOOP UNTIL PIN(2)` say how long |
| `FOR I = 1 TO 10 STEP 3` ... `NEXT` | what is between them with I at 1, 4, 7 and 10 |
| `EXIT` | leaves the loop it is in |
| `IF A > 5 THEN HIGH 7 ELSE LOW 7` | one or the other |
| `IF A > 5 THEN` ... `ELSE IF A > 3 THEN` ... `ELSE` ... `END IF` | the same over several lines |
| `GOTO AGAIN` | goes on at the line that begins with `AGAIN:` |
| `GOSUB BEEP` ... `RETURN` | goes to `BEEP:` and comes back |
| `ON A GOTO ONE, TWO` | to the first if A is 1, to the second if it is 2; also with `GOSUB` |
| `END` | stops |

## Numbers

Numbers are **whole**, from -32768 to 32767. A name for one is as long as you like: `A = 5`, `STEPS_LEFT = 12`. It is 0 until you give it something.

| Word | Gives |
|---|---|
| `+ - * /`, `MOD` | the sums; `7 / 2` is 3, and `7 MOD 2` is the 1 that is left |
| `= <> < > <= >=` | -1 if it is so, 0 if not |
| `AND OR XOR NOT` | join two of those, or the bits of two numbers |
| `RND(6)` | a number by chance, 1 to 6 |
| `ABS(A)`, `SGN(A)`, `MIN(A, B)`, `MAX(A, B)` | without its sign; the sign; the smaller; the larger |
| `PICK(N, 5, 8, 13)` | the Nth of a list, counted from 0 |
| `DIM A(9)` | makes a row, from A(0) to A(9) |
| `CONST DARK = 300` | a name for a number that never changes. It takes no memory |
| `DATA 3, 5, 8`, `READ A`, `RESTORE` | a list in the program, the next number of it, back to its start |
| `$FF`, `%1010` | hexadecimal and binary numbers |

## Three habits

**Two levels, not one.** What is measured always trembles a little. Switch on below one level and off above another, and nothing flickers at the edge:

```
' Lights the lamp on pin 7 when it gets dark.
' Pin 1 sits between a photocell to VCC and
' 10k to GND: the darker, the lower.
CONST DARK = 300, BRIGHT = 400
DO
  L = LEVEL(1)   ' 0 to 1000 thousandths of VCC
  IF L < DARK THEN HIGH 7
  IF L > BRIGHT THEN LOW 7
  WAIT 8
LOOP
```

**Wait for the finger to leave.** A chip looks at a button hundreds of times while you press it. To count each press once, wait for both ends:

```
DO
  WAIT UNTIL PIN(2)
  N = N + 1
  FLIP 7
  WAIT UNTIL NOT PIN(2)
LOOP
```

**Remember where you are.** A machine that does one thing after the other is easiest to write in just that order, with a `WAIT` for whatever each step waits for. The traffic light under [Boards with a program](Boards-with-a-program) is one.

## See also

| | |
|---|---|
| **[Microcontroller (VT430)](Microcontroller-VT430)** | A whole small computer in one chip. You write its program, and it does it on your own board. |
| **[Boards with a program](Boards-with-a-program)** | A night light, a crossing, a doorbell, dice and a code lock. One chip each, and a program you can change. |
| **[BASIC](BASIC)** | The language of the Voltaic-65: every word it knows, and what it says when something is wrong. |
