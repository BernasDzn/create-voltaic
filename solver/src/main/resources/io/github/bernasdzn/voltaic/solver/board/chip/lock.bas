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
