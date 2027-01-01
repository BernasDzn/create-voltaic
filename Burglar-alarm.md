[Machines to print](Machines-to-print) › Doors and alarms

**A mat at the door and a cash box, each on a loop that trips when it is stepped on, opened or cut.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-alarm-10.png" alt="Burglar alarm, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-alarm-10-b.png" alt="Burglar alarm, opened">

</details>

1. Lever down for power.
2. Switch **ARMED** on. All stays quiet.
3. Step on the mat, or open the chest. Its lamp lights and stays lit, the siren sounds, the lamp on the roof flashes.
4. Switch ARMED off to stop it. **TRIPPED** stays lit until you press **CLEAR**, even through a power cut.

## Inside

| Board | Does |
|---|---|
| Zone, two | a resistor beside the sensor, and a [reed](Redstone-relay) across it that closes on redstone |
| Loops | four [comparators](Quad-comparator-VT339). Each loop rests at half the supply. Closed, it falls; cut, it rises. Both trip it |
| Zones | a [thyristor](Thyristor-SCR) for each loop holds its lamp from one pulse |
| Siren | a [timer](Timer-VT555) for the wail and the strobe |
| Memory | a flip-flop that lives off a [coin cell](Coin-cell) when the power is gone |

Cutting the wire is no way round it: that is why the resistor sits at the sensor and not in the case.

## See also

| | |
|---|---|
| **[Quad comparator (VT339)](Quad-comparator-VT339)** | Four comparators in one package, for ladders and windows. |
| **[Thyristor (SCR)](Thyristor-SCR)** | A diode that waits for a pulse on its gate, then stays on until its current stops. |
| **[Coin cell](Coin-cell)** | A 3 V battery on the board, good for a few milliamps for a few days. |
