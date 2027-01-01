[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-serial_port.png" alt="Serial port (VT6850)" width="320" align="right">

**Turns bytes into a row of bits on one wire, and such a row back into bytes. Made for tape.**

A byte written to it leaves on **TX** bit after bit. What comes in on **RX** is put together again, and it says when a byte is whole. It sends 25,000,000 bits a second divided by the ohms at **SET**: 39 kΩ gives 640.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-serial_port-22.png" alt="The data lines are wired to 66, the letter B. Click A0 up, then PHI2 up and down: that writes 66 to the settings, and it begins to send ones. Now A0 down, and PHI2 up and down: in the row of ones there is the letter, once each time.">

*The data lines are wired to 66, the letter B. Click A0 up, then PHI2 up and down: that writes 66 to the settings, and it begins to send ones. Now A0 down, and PHI2 up and down: in the row of ones there is the letter, once each time.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Its four registers

| A0 | Write | Read |
|---|---|---|
| 0 | a byte to send | the byte that came, and takes it |
| 1 | 1 listens, 2 sends, 3 both, 0 rests | how it stands |

How it stands: bit 7, a byte came. Bit 6, there is room for one to send. Bit 5, all is sent. Bit 3, there is a signal on RX.

## How a bit looks

The line goes over at the start of every bit, and once more in the middle of a **one**. A byte is a nought, its eight bits from the lowest up, and a one. Between bytes there are only ones.

So it doesn't matter which way up the signal comes, nor whether it runs an eighth too slow or a quarter too fast. That is what a tape does to it.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 5 V. |
| **GND** | Ground. |
| **D0** | The byte's ones, in and out. D7 counts 128. |
| **A0** | Low: the data. High: the settings, and how it stands. |
| **R/W** | High reads, low writes. |
| **/CS** | Low chooses the chip. |
| **PHI2** | What is written is taken as it falls. |
| **/RES** | Low stops it, at the next beat of PHI2. |
| **SET** | A resistor from here to ground sets how fast the bits go. |
| **RX** | The bits that come in. |
| **TX** | The bits that go out. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-serial_port-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Serial Port (VT6850) |

## See also

| | |
|---|---|
| **[Programs on tape](Programs-on-tape)** | SAVE and LOAD with the Tape Recorder, at sixty letters a second. |
| **[Tape Recorder](Tape-Recorder)** | Magnetises a moving tape with any small current, and gives it back as millivolts. |
| **[Data over the air](Data-over-the-air)** | Send four-bit words from one board to another, by radio. |
