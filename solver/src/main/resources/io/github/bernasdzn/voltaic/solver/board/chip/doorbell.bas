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
