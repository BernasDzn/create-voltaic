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
