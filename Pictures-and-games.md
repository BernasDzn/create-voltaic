[Computers](Computers) › Using one

**Colours, characters, points and keys. All that Snake is made of.**

The screen is a grid of characters. The Voltaic-65's has 48 across and 32 down, and `WIDTH` and `HEIGHT` say so to a program, so that it fits any screen. The place 0,0 is at the top left.

| Word | Does |
|---|---|
| `CLS` | clears it, in the colours of the moment |
| `COLOR 14,1` | writes in yellow on blue from now on |
| `AT 10,5` | the next PRINT goes to column 10 of row 5 |
| `PUT X,Y,179,12` | puts character 179 there, in red. The last number may be left out |
| `PLOT X,Y,10` | a small point, four to a character: twice as many across and down |
| `CHAR(X,Y)` | which character is there. 32 is nothing |

## Colours

| 0 to 7 |  | 8 to 15 |  |
|---|---|---|---|
| 0 | black | 8 | dark grey |
| 1 | blue | 9 | light blue |
| 2 | green | 10 | light green |
| 3 | cyan | 11 | light cyan |
| 4 | red | 12 | light red |
| 5 | purple | 13 | pink |
| 6 | brown | 14 | yellow |
| 7 | light grey | 15 | white |

```
10 CLS
20 FOR A=0 TO 720 STEP 3
30 R=A/18
40 X=WIDTH+SIN(A)*R/100
50 Y=HEIGHT+COS(A)*R/100
60 PLOT X,Y,9+A/120
70 NEXT
80 WAIT
```

## Characters

32 to 126 are the letters and signs as everywhere. Above them:

| Codes | Are |
|---|---|
| 128 to 143 | the quarters of a place, which PLOT uses. 143 is all of it |
| 144 to 159 | lines and corners, for frames and tracks |
| 160 to 167 | bars, from one line high to full |
| 168 to 175 | the same from the left |
| 176 to 178 | three shades |
| 179, 180, 181 | a ball, a ring, a diamond |
| 182, 183 | a heart, a star |
| 184 to 187 | arrows up, down, left, right |
| 188 to 191 | a ship, an invader, a man, a tree |
| 192 to 199 | a ghost, a coin, a box, a disk, two dots, a speck, a cross |

`FOR I=128 TO 199:PRINT CHR$(I);:NEXT` shows them.

## Keys

| Word | Gives |
|---|---|
| `KEY` | the code of the key that was struck, or 0. The arrows are 28 up, 29 down, 30 left, 31 right, Return is 13 |
| `KEY$` | the same as a text |
| `HELD` | the keys that are down right now, added up: 1 up, 2 down, 4 left, 8 right, 16 space, 32 Return, 64 Shift |

`KEY` is for menus, `HELD` for steering. `HELD AND 4` is not 0 as long as the left arrow is down.

```
10 REM A BALL THAT YOU STEER
20 CLS:X=WIDTH/2:Y=HEIGHT/2
30 PUT X,Y,179,12
40 K=HELD:U=X:V=Y
50 IF K AND 1 THEN V=Y-1
60 IF K AND 2 THEN V=Y+1
70 IF K AND 4 THEN U=X-1
80 IF K AND 8 THEN U=X+1
90 IF U<0 OR U>=WIDTH THEN U=X
100 IF V<0 OR V>=HEIGHT THEN V=Y
110 IF U=X AND V=Y THEN 130
120 PUT X,Y,32:X=U:Y=V:PUT X,Y,179,12
130 WAIT 1:GOTO 40
```

`WAIT 1` gives it sixteen steps a second, which is quick enough for a game and leaves the computer time to rest. Read `LIST` of SNAKE and BRICKS for the rest: they are about thirty lines each.

> **Note:** Everyone near the screen sees it. The one who sits at the keyboard can have it fill their window, or press the eye to look past it into the room.

## See also

| | |
|---|---|
| **[BASIC](BASIC)** | The language of the Voltaic-65: every word it knows, and what it says when something is wrong. |
| **[LED Screen](LED-Screen)** | A screen of coloured LEDs for a bus. Put several together, and they make one. |
