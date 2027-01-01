[Machines to print](Machines-to-print) › Reckoning and games

**Three reels that stop one after another. Two alike pay a coin, three alike a stream of them.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-slots-10.png" alt="Slot machine, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-slots-10-b.png" alt="Slot machine, opened">

</details>

1. Fill the **dropper** under the reels with what it should pay out.
2. Lever down.
3. **SPIN**, and wait for the third reel.

Two neighbours alike pay one item, three alike keep it paying for a few seconds and light WINNER until the next spin.

## Inside

| Board | Does |
|---|---|
| Times | one press gives three pulses, the second longer than the first and the third longer still: up to five seconds |
| Reel, three times | a [Schmitt trigger](Hex-Schmitt-inverter-VT4014) oscillator that runs while its pulse lasts, and a [decade counter](Decade-counter-VT4090) that it turns |
| Judge | two [magnitude comparators](4-bit-magnitude-comparator-VT4085) look at neighbours |
| Cashier | a pulse for the comparator behind the dropper |
| Winner | a [thyristor](Thyristor-SCR): fired once, it keeps its lamps lit by itself until the spin takes its current away |

Where does the chance come from? From you. A slow wave goes up and down on the Times board all the while, five seconds from top to top, and the moment you press decides where on it the spin begins. Higher up, the reels run longer.

## See also

| | |
|---|---|
| **[4-bit magnitude comparator (VT4085)](4-bit-magnitude-comparator-VT4085)** | Compares two 4-bit numbers: smaller, equal or greater. |
| **[Thyristor (SCR)](Thyristor-SCR)** | A diode that waits for a pulse on its gate, then stays on until its current stops. |
| **[Hex Schmitt inverter (VT4014)](Hex-Schmitt-inverter-VT4014)** | Six inverters that ignore noise: they switch at one voltage going up and at another coming down. |
