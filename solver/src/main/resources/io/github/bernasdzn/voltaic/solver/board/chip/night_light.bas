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
