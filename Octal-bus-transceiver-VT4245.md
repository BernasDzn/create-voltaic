[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bus_transceiver.png" alt="Octal bus transceiver (VT4245)" width="320" align="right">

**Eight buffers that work either way, to join two buses.**

Memory both listens and talks on the same wires. This sits between two such buses, and **DIR** says who is talking.

| /OE | DIR |  |
|---|---|---|
| 0 | 1 | A drives B |
| 0 | 0 | B drives A |
| 1 | either | apart |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bus_transceiver-21.png" alt="Each side has a weak signal of its own, through 10 kΩ. Whichever side is driven has to give way.">

*Each side has a weak signal of its own, through 10 kΩ. Whichever side is driven has to give way.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Carry a high from B to A

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bus_transceiver-21-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Turn DIR only while /OE is high, or both sides push at once for a moment. Whatever else is on the side that is being driven has to have let go.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **DIR** | High: A drives B. Low: B drives A. |
| **/OE** | High: neither side drives. |
| **A1** | First line on the A side. |
| **B1** | First line on the B side, opposite A1. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bus_transceiver-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Octal Bus Transceiver (VT4245) |
