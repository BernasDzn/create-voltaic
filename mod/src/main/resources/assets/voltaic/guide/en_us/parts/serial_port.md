---
part: SERIAL_PORT
order: 5
summary: Turns bytes into a row of bits on one wire, and such a row back into bytes. Made for tape.
tags: 6850, serial, uart, acia, tape, modem, bits, data, save, load, computer
see: computers/tape, radio/tape_recorder, radio/data
leads:
  VCC: Supply, 5 V.
  GND: Ground.
  D0: The byte's ones, in and out. D7 counts 128.
  A0: Low: the data. High: the settings, and how it stands.
  R/W: High reads, low writes.
  /CS: Low chooses the chip.
  PHI2: What is written is taken as it falls.
  /RES: Low stops it, at the next beat of PHI2.
  SET: A resistor from here to ground sets how fast the bits go.
  RX: The bits that come in.
  TX: The bits that go out.
---
A byte written to it leaves on **TX** bit after bit. What comes in on **RX** is put together again, and it says when a byte is whole. It sends 25,000,000 bits a second divided by the ohms at **SET**: 39 kΩ gives 640.

```demo
supply: 5
part: serial_port 2,4 right
part: R 5,2 up 250k
part: J 6,3 left 5
trace: 5,2 5,4
trace: 0,9 11,9 11,4 10,4
trace: 2,4 2,5 3,5 3,7
trace: 2,0 2,4
trace: 6,4 6,5 3,5
trace: 8,7 8,5 6,5
trace: 4,7 4,8 2,8 2,7
trace: 7,7 4,7
trace: 9,7 9,8 7,8 7,7
trace: 10,7 9,7
trace: 9,4 9,7
trace: 8,4 9,4
trace: 5,1 8,1 8,4
trace: 4,4 4,1 5,1
trace: 12,9 12,3 8,3
trace: 0,3 1,3
trace: 6,3 7,3 7,4
trace: 12,0 3,0 3,4
pin: VCC 2,0
pin: GND 12,9
pin: IN 0,9 A0
pin: IN 0,3 PHI2
pin: OUT 12,0 TX
plot: TX 0..5 | TX, V
span: 0.2
caption: The data lines are wired to 66, the letter B. Click A0 up, then PHI2 up and down: that writes 66 to the settings, and it begins to send ones. Now A0 down, and PHI2 up and down: in the row of ones there is the letter, once each time.
```

## Its four registers

| A0 | Write | Read |
|---|---|---|
| 0 | a byte to send | the byte that came, and takes it |
| 1 | 1 listens, 2 sends, 3 both, 0 rests | how it stands |

How it stands: bit 7, a byte came. Bit 6, there is room for one to send. Bit 5, all is sent. Bit 3, there is a signal on RX.

## How a bit looks

The line goes over at the start of every bit, and once more in the middle of a **one**. A byte is a nought, its eight bits from the lowest up, and a one. Between bytes there are only ones.

So it doesn't matter which way up the signal comes, nor whether it runs an eighth too slow or a quarter too fast. That is what a tape does to it.
