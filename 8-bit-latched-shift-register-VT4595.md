[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shift_register_8.png" alt="8-bit latched shift register (VT4595)" width="320" align="right">

**Eight outputs from three wires: send the bits one by one, then show them all at once.**

Bits march in at **SER**, one for each rise of **SRCLK**, while the outputs stand still. When all are in place, a rise of **RCLK** shows them.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shift_register_8-18.png" alt="Set SER, then press B1 to shift. Press B2 to show what has been shifted. To make 1 0 1: shift a one, a zero and a one.">

*Set SER, then press B1 to shift. Press B2 to show what has been shifted. To make 1 0 1: shift a one, a zero and a one.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the first and the third

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shift_register_8-18-b.png" alt="The same circuit, solved">

</details>

## Wiring it

/CLR to VCC, /OE to ground. For sixteen outputs, take QH' to the SER of another one and join their two clocks: still three wires.

The older [shift register](8-bit-shift-register-VT4164) shows its bits as they march by. That does for LEDs, but not for relays.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **SER** | The next bit. |
| **SRCLK** | Each rise shifts the bits along by one and takes SER in at QA. |
| **RCLK** | A rise puts the shifted bits on the outputs. |
| **QA** | First output: the newest bit. QB to QH follow. |
| **QH'** | Out to the next chip's SER. |
| **/CLR** | Low empties the shift register. Tie it to VCC. |
| **/OE** | High lets go of the outputs. Tie it to ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-shift_register_8-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 8-Bit Latched Shift Register (VT4595) |
