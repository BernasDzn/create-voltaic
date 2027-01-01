[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-serial_in_register.png" alt="8-bit shift register (VT4164)" width="320" align="right">

**An eight-bit shift register with every bit on a lead.**

On each rise of the [clock](Glossary#clock) QA takes the next bit and every other output takes its neighbour's. A pattern put in at one end walks along to the other.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-serial_in_register-16.png" alt="Click DATA to choose a one or a zero, and press B1 to clock it in.">

*Click DATA to choose a one or a zero, and press B1 to clock it in.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Get a light to the third LED

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-serial_in_register-16-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- **A running light:** a [timer](Timer-VT555) on CLK, and QH back to A through an [inverter](Hex-inverter-VT4004). It fills up, then empties.
- **A delay:** a signal comes out at QH eight clocks after it went in.
- **A reader for serial data**, when nobody minds that the outputs move while it arrives. If they do, use the [595](8-bit-latched-shift-register-VT4595).

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **A** | The next bit is A AND B. Join them, or tie one to VCC. |
| **B** | See A. |
| **CLK** | Each rise moves every bit one place along. |
| **/CLR** | Low empties it at once. |
| **QA** | The newest bit. QB to QH hold older ones. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-serial_in_register-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 8-Bit Shift Register (VT4164) |
