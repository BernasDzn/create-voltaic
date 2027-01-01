[Machines to print](Machines-to-print) › The workshop

**120 V of mains in, five steady voltages out, one of them yours to set.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-supply-10.png" alt="Bench supply, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-supply-10-b.png" alt="Bench supply, opened">

</details>

1. Lever down.
2. Take your wires off the posts on the lower board: **+12**, **+5**, **+3.3**, **−5** and **ADJ**, with GND beside them.
3. The knob sets ADJ from 1.25 to 14 volts, and the little meter shows it.

It gives about 200 mA on each. The boards of this chapter run off it, one or two at a time.

## Inside

| Board | Does |
|---|---|
| Plus, minus | a [fuse that heals](Resettable-fuse), a [transformer](Transformer), a [bridge](Bridge-rectifier) and 4,400 µF: a rough 17 V either side of ground |
| Regulators | [+12](12-V-regulator-VT7812), [+5](5-V-regulator-VT7805), [+3.3](3.3-V-regulator-VT1117) and [−5](Minus-5-V-regulator-VT7905) |
| Adjust | an [adjustable regulator](Adjustable-regulator-VT317), its knob and its meter |

The source inside is 120 V AC at 60 Hz. Swap it for your own mains and it runs off the town.

## See also

| | |
|---|---|
| **[Bridge rectifier](Bridge-rectifier)** | Four diodes in one block that turn AC into DC. |
| **[Adjustable regulator (VT317)](Adjustable-regulator-VT317)** | A regulator you set with two resistors, from 1.25 V up. |
| **[Alternating current](Alternating-current)** | It swings to and fro fifty times a second. What the numbers mean when nothing stands still. |
