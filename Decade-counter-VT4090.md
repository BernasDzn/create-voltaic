[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-decade_counter.png" alt="Decade counter (VT4090)" width="320" align="right">

**Counts from 0 to 9 and starts again.**

A counter that thinks in tens. It is really two: one divides by two, the other by five. Join **QA to CKB** and they count a digit together.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-decade_counter-18.png" alt="The LEDs count 8, 4, 2, 1 and never pass 9. RESET holds it at 0.">

*The LEDs count 8, 4, 2, 1 and never pass 9. RESET holds it at 0.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Hold it at zero

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-decade_counter-18-b.png" alt="The same circuit, solved">

</details>

## Wiring it

> **Warning:** Its supply is not in the corners. VCC is the fifth lead and GND the tenth.

- Tie R01 and R02 to ground to let it count, and R91 and R92 as well.
- Its outputs go straight into a [segment driver](Seven-segment-driver-VT14511) for a digit you can read.
- **Tens:** QD of one into CKA of the next. QD falls when 9 turns to 0, which is just when the next digit should step.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **CKA** | Clock of the divide-by-two, which is QA. Counts as it falls. |
| **CKB** | Clock of the divide-by-five. Join it to QA to count to ten. |
| **R01** | With R02 high as well: go to 0. |
| **R02** | See R01. |
| **R91** | With R92 high as well: go to 9. |
| **R92** | See R91. |
| **QA** | Counts 1. QB, QC and QD count 2, 4 and 8. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-decade_counter-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Decade Counter (VT4090) |
