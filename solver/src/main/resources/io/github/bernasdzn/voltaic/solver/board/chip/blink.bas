' A light on pin 7 that blinks.
DO
  HIGH 7
  WAIT 8         ' sixteenths of a second
  LOW 7
  WAIT 8
LOOP
