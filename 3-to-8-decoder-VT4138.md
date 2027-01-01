[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-decoder_3to8.png" alt="3-to-8 decoder (VT4138)" width="320" align="right">

**Turns a number from 0 to 7 into one low output out of eight.**

C, B and A are a number in binary. The output with that number goes **low**, and the other seven stay high.

| C | B | A | Low |
|---|---|---|---|
| 0 | 0 | 0 | /Y0 |
| 0 | 0 | 1 | /Y1 |
| 0 | 1 | 0 | /Y2 |
| 0 | 1 | 1 | /Y3 |
| 1 | 0 | 0 | /Y4 |
| 1 | 0 | 1 | /Y5 |
| 1 | 1 | 0 | /Y6 |
| 1 | 1 | 1 | /Y7 |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-decoder_3to8-29.png" alt="The LEDs hang from VCC, so the low output is the one that lights.">

*The LEDs hang from VCC, so the low output is the one that lights.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light number 5

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-decoder_3to8-29-b.png" alt="The same circuit, solved">

</details>

## Wiring it

- **To light LEDs:** VCC, resistor, LED, output, as here.
- **To choose one of several chips:** most have an enable that works on a low, and this gives exactly that.
- **For sixteen outputs:** two decoders with a fourth bit on G1 of one and /G2A of the other.

Tie G1 to VCC and both /G2 to ground when you don't need them.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **A** | Counts 1. |
| **B** | Counts 2. |
| **C** | Counts 4. |
| **G1** | Must be high for any output to go low. |
| **/G2A** | Must be low. |
| **/G2B** | Must be low. |
| **/Y0** | Low when the number is 0. /Y1 to /Y7 follow. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-decoder_3to8-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 3-to-8 Decoder (VT4138) |
