[Things to build](Things-to-build) › Boards

**A night light, a crossing, a doorbell, dice and a code lock. One chip each, and a program you can change.**

Open the saved layouts at a [Drafting Table](Drafting-Table) (the folder) and choose from the group *Programmed*. They run on 12 V, and take a [battery](Lead-Acid-Battery) as it is. Each has one [Microcontroller](Microcontroller-VT430) with a program in it. Right-click the chip on the finished board to read it and to [change it](Programming-the-microcontroller).

An output of theirs gives a few milliamps. For a lamp or a door, let it work a [relay](Relay).

## Blinking light

The least a chip can do. Change the numbers behind `WAIT` and see.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-chip_boards-18.png" alt="Boards with a program">

<sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Night light

On in the dark, off in the light, and nothing in between makes it flicker. The numbers at its top say how dark.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-chip_boards-29.png" alt="Boards with a program">

- [ ] **Try:** Switch it on

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-chip_boards-29-b.png" alt="The same circuit, solved">

</details>

## Traffic light

Green until somebody presses the button. Then amber, red with a beep for whoever can't see it, and back again.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-chip_boards-41.png" alt="Boards with a program">

- [ ] **Try:** Stop the cars

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-chip_boards-41-b.png" alt="The same circuit, solved">

</details>

```
' Red, amber and green on pins 5, 6 and 7.
' Whoever presses the button on pin 2 may cross.
DO
  PINS(5 TO 7) = %100      ' green
  WAIT 3 SECONDS
  WAIT UNTIL PIN(2)
  PINS(5 TO 7) = %010      ' amber
  WAIT 1 SECOND
  PINS(5 TO 7) = %001      ' red
  FOR I = 1 TO 10
    SOUND 1000, 1
    WAIT 7
  NEXT
  PINS(5 TO 7) = %011      ' red and amber
  WAIT 1 SECOND
LOOP
```

## Doorbell

A tune at the press of a button, its own or one at the door: wire that from the supply to PUSH. The tune is in the `DATA` lines, hertz and length.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-chip_boards-74.png" alt="Boards with a program">

```
' Plays a tune when the button on pin 2 is pressed.
' A speaker or headphones on SPK.
DO
  WAIT UNTIL PIN(2)
  RESTORE
  DO
    READ NOTE, LENGTH
    IF LENGTH = 0 THEN EXIT
    SOUND NOTE, LENGTH
  LOOP
LOOP
' hertz, then sixteenths of a second
DATA 659, 3, 523, 3, 587, 3, 392, 7
DATA 392, 3, 587, 3, 659, 3, 523, 7
DATA 0, 0
```

## Dice

Press, and they roll slower and slower until they lie. `RND(6)` throws, and `PICK` turns the number into the seven lamps.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-chip_boards-103.png" alt="Boards with a program">

```
' Seven lamps on pins 5 to 11, set as on a die:
'   5     9
'   6 11 10
'   7     8
' The button on pin 2 throws it.
DO
  WAIT UNTIL PIN(2)
  FOR I = 1 TO 12
    N = RND(6)
    PINS(5 TO 11) = PICK(N, 0, 64, 9, 73, 29, 93, 63)
    SOUND 400 + N * 100, 1
    WAIT I / 3
  NEXT
  WAIT UNTIL NOT PIN(2)
LOOP
```

## Code lock

Three keys, and four presses of them in the right order: 2, 4, 4, 3. It opens for five seconds. Wrong, and it growls. Change the order in its last line, and how many in its first.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-chip_boards-130.png" alt="Boards with a program">

- [ ] **Try:** Open it: 2, 4, 4, 3

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-chip_boards-130-b.png" alt="The same circuit, solved">

</details>

```
' Opens pin 7 for five seconds after the right keys.
' Three buttons, on pins 2, 3 and 4.
CONST KEYS = 4
DO
  RIGHT = 1
  RESTORE
  FOR I = 1 TO KEYS
    GOSUB press
    READ CODE
    IF K <> CODE THEN RIGHT = 0
  NEXT
  IF RIGHT THEN
    HIGH 7
    SOUND 1500, 4
    WAIT 5 SECONDS
    LOW 7
  ELSE
    SOUND 200, 12
  END IF
LOOP

press:
  WAIT UNTIL PINS(2 TO 4) <> 0
  K = 2
  IF PIN(3) THEN K = 3
  IF PIN(4) THEN K = 4
  SOUND 800, 1
  WAIT UNTIL PINS(2 TO 4) = 0
RETURN

DATA 2, 4, 4, 3
```

## See also

| | |
|---|---|
| **[Microcontroller (VT430)](Microcontroller-VT430)** | A whole small computer in one chip. You write its program, and it does it on your own board. |
| **[Programming the microcontroller](Programming-the-microcontroller)** | Every word that the small programmable chip knows, with programs to copy. |
| **[Boards that notice things](Boards-that-notice-things)** | Heat, dark, noise, speed and iron. Five boards that are ready in the drafting table. |
