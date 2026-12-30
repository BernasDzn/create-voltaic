---
title: Boards with a program
group: boards
order: 2
icon: microcontroller_chip
summary: A night light, a crossing, a doorbell, dice and a code lock. One chip each, and a program you can change.
tags: microcontroller, vt430, blink, night light, traffic light, crossing, doorbell, bell, dice, die, lock, code, keypad, program
see: parts/microcontroller, computers/chip_language, builds/sensor_boards
---
Open the saved layouts at a [Drafting Table](item:voltaic:drafting_table) (the folder) and choose from the group *Programmed*. They run on 12 V, and take a [battery](guide:power/battery) as it is. Each has one [Microcontroller](guide:parts/microcontroller) with a program in it. Right-click the chip on the finished board to read it and to [change it](guide:computers/chip_language).

An output of theirs gives a few milliamps. For a lamp or a door, let it work a [relay](guide:parts/relay).

## Blinking light

The least a chip can do. Change the numbers behind `WAIT` and see.

```demo
layout: chip/blink
read: OUT1 | LAMP, V
plot: OUT1 0..12 | LAMP, V
span: 3
```

## Night light

On in the dark, off in the light, and nothing in between makes it flicker. The numbers at its top say how dark.

```demo
layout: chip/night_light
slider: light 0.1..10k log = 300 | Light, lux
read: OUT1 | LAMP, V
goal: Switch it on | OUT1 > 8
solve: light=0.3 wait=10
```

## Traffic light

Green until somebody presses the button. Then amber, red with a beep for whoever can't see it, and back again.

```demo
layout: chip/traffic_light
read: RED > 6 | Red, ?
read: AMBER > 6 | Amber, ?
read: GREEN > 6 | Green, ?
goal: Stop the cars | RED > 6 and AMBER < 6
solve: B1.set=1 wait=4
solve: B1.set=0 wait=1
```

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

```demo
layout: chip/doorbell
drive: PUSH = 0
plot: SP1.volts | Speaker, V
span: 3
```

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

```demo
layout: chip/dice
read: (E1.glow > 0.1) + (E2.glow > 0.1) + (E3.glow > 0.1) + (E4.glow > 0.1) + (E5.glow > 0.1) + (E6.glow > 0.1) + (E7.glow > 0.1) | Lamps lit, 1
```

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

```demo
layout: chip/lock
read: OUT1 | OPEN, V
goal: Open it: 2, 4, 4, 3 | OUT1 > 8
solve: B1.set=1 wait=0.25
solve: B1.set=0 wait=0.25
solve: B3.set=1 wait=0.25
solve: B3.set=0 wait=0.25
solve: B3.set=1 wait=0.25
solve: B3.set=0 wait=0.25
solve: B2.set=1 wait=0.25
solve: B2.set=0 wait=0.25
```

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
