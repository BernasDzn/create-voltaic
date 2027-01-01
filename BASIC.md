[Computers](Computers) › Using one

**The language of the Voltaic-65: every word it knows, and what it says when something is wrong.**

Type a line and press Return, and the computer does it at once: `PRINT 6*7`. Begin the line with a **number** and it keeps it instead. The numbers say in which order the lines are run.

```
10 PRINT "HOW FAR SHALL I COUNT";
20 INPUT N
30 FOR I=1 TO N:PRINT I,I*I:NEXT
40 PRINT "DONE"
```

`RUN` starts it. **Ctrl+C** or the STOP key stops it.

> **Tip:** Copy a program from here or from the game's guide. Sit down at the keyboard and press Ctrl+V: it types it in for you.

## Changing a program

- A line with the number of one that is there takes its place. The number alone takes the line away.
- Go up to any line on the screen with the arrow keys, change it, and press Return on it. That is the quickest way to mend something: `LIST` it, and write over it.
- Leave gaps between the numbers, 10, 20, 30, so that there is room for what you forget.

| Command | Does |
|---|---|
| `RUN` | starts the program |
| `LIST`, `LIST 100-200` | shows it, or a part of it |
| `NEW` | forgets it |
| `LOAD` | says which programs are built in: SNAKE, BRICKS, GUESS, CURVES, MAZE, PANEL, RADIO |
| `LOAD SNAKE` | fetches one of them |
| `SAVE "NAME"`, `LOAD "NAME"` | keep it on [tape](Programs-on-tape), and fetch it again |
| `SAVE "NAME",1`, `LOAD "NAME",1`, `FILES 1`, `KILL "NAME",1` | the same in a [store](Computers-on-a-cable) on the cable, station 1 |
| `FREE` | how much memory is left |
| `HELP` | all its words, on the screen |

## Numbers and texts

Numbers are **whole**, from -32768 to 32767. `7/2` is 3, and `7 MOD 2` is the 1 that is left. `$` before a number means hexadecimal: `$FF` is 255.

A name for a number has up to eight letters: `X`, `SCORE`. You can have 38 long ones beside A to Z. A text has one letter and a `$`: `A$="HELLO"`. It holds up to 47 characters. `DIM X(100)` makes a row of numbers from X(0) to X(100), and `DIM B(9,9)` a square of them.

`+ - * /` and `MOD` reckon, `= < > <= >= <>` compare, `AND OR XOR NOT` join. A true comparison is worth -1, a false one 0. `+` also puts texts together.

## The program's words

| Word | Does |
|---|---|
| `PRINT A;B` | writes; after `;` it goes right on, after `,` at the next eighth column, and with neither on a new line |
| `INPUT "NAME";A$` | asks, and waits for an answer |
| `LET A=5`, `A=5` | gives a value to a name |
| `IF A>5 THEN PRINT "BIG" ELSE PRINT "SMALL"` | one or the other, to the end of the line |
| `IF A=0 THEN 100` | goes to line 100 if it is so |
| `GOTO 100` | goes on at line 100 |
| `GOSUB 500`, `RETURN` | goes to 500 and comes back |
| `ON A GOTO 100,200` | to the first line if A is 1, to the second if it is 2 |
| `FOR I=1 TO 10 STEP 2`, `NEXT` | does what is between them for each I, and once at least |
| `DATA 3,5,"X"`, `READ A`, `RESTORE` | a list in the program, the next thing from it, back to its start |
| `WAIT 16` | waits for 16 sixteenths of a second |
| `WAIT` | waits for a key |
| `END` | that's all |
| `REM` | a note to yourself |

`:` puts several on one line. Whatever draws is under [Pictures and games](Pictures-and-games), whatever goes out on wires under [A factory on wires](A-factory-on-wires). `METER`, `LINK`, `STOCK` and `ORDER` are under [A factory that runs itself](A-factory-that-runs-itself), `STATION`, `SEND` and `HEARD$` under [Computers by radio](Computers-by-radio), `SHARE`, `ASK`, `SHARED`, `KEEP` and `KEPT$` under [Computers on a cable](Computers-on-a-cable).

## Its functions

| Function | Gives |
|---|---|
| `RND(6)` | a number from 1 to 6, by chance |
| `ABS(X)`, `SGN(X)` | X without its sign; the sign, -1, 0 or 1 |
| `SQR(X)` | the root, its whole part |
| `SIN(X)`, `COS(X)` | of X degrees, in hundredths: `SIN(90)` is 100 |
| `TIME` | sixteenths of a second since it was switched on |
| `LEN(A$)`, `VAL(A$)`, `ASC(A$)` | how long it is, the number it begins with, the code of its first letter |
| `LEFT$(A$,3)`, `RIGHT$(A$,3)`, `MID$(A$,2,3)` | three letters from the left, from the right, from the second on |
| `CHR$(65)`, `STR$(5)` | the letter with that code; a number as a text |

## When something is wrong

`<- WHAT?` under a line means that it can't be read, and points at the place. Mistakes that only show while it runs stop it and name the line: `OUT OF RANGE IN 120`.

## How fast is it?

Every line is turned into the processor's own code as you enter it, so a program runs as fast as the machine can: about a thousand simple lines a second with the clock turned up. The **knob on the clock board** sets the pace.

A program that waits costs the server next to nothing, and one that turns round and round as fast as it can costs the most there is. So put a `WAIT 1` in every loop that only waits for something.

`POKE address,byte` and `PEEK(address)` reach all of the memory, and `SYS address` runs machine code. See [where everything is](Building-your-own#where-everything-is).

## See also

| | |
|---|---|
| **[Pictures and games](Pictures-and-games)** | Colours, characters, points and keys. All that Snake is made of. |
| **[A factory that runs itself](A-factory-that-runs-itself)** | Three ports with which a program reads every gauge, throws every switch, and orders from your warehouse. What a computer is for. |
| **[Programs on tape](Programs-on-tape)** | SAVE and LOAD with the Tape Recorder, at sixty letters a second. |
| **[Computers on a cable](Computers-on-a-cable)** | Two wires join several Voltaic-65s. They send each other messages, read each other's numbers, and keep their programs on one drum. |
