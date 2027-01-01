[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-priority_encoder.png" alt="Priority encoder (VT4148)" width="320" align="right">

**Tells you the number of the highest input that is pulled low.**

The opposite of a [decoder](3-to-8-decoder-VT4138): eight lines in, a number out. If several lines are low at once, the highest wins and the others wait.

Everything on it is upside down. A line speaks by going **low**, and the number comes out with low for one.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-priority_encoder-21.png" alt="Click an input to pull it low. The three green LEDs show the number, 4 2 1, and the yellow one says that somebody called.">

*Click an input to pull it low. The three green LEDs show the number, 4 2 1, and the yellow one says that somebody called.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Read out the number 6

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-priority_encoder-21-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Eight buttons to ground with a [resistor network](Resistor-network) as pull-ups, and you have a keyboard on three wires. Watch **/GS** to know a key is down at all: number 0 and nothing look the same on the other three.

Tie /EI to ground, and the inputs you don't use to VCC.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **/0** | Input 0, lowest in rank. Low means "me". |
| **/7** | Input 7, highest in rank. |
| **/EI** | Low switches it on. |
| **/A0** | Counts 1, and is low for a one. |
| **/A1** | Counts 2, low for a one. |
| **/A2** | Counts 4, low for a one. |
| **/GS** | Low while any input is low. |
| **/EO** | Low while none is. To the next chip's /EI. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-priority_encoder-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Priority Encoder (VT4148) |
