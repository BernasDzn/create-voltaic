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
