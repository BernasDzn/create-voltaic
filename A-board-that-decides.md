[Lessons](Lessons) › Your own boards

**A transistor is a switch that a voltage works. Add a sensor, and the lamp knows when it is dark.**

A [MOSFET](N-MOSFET) has three legs. Current goes from **D** to **S**, but only while the third one, **G**, is a few volts up. The gate itself takes nothing. So something very weak can switch something strong.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/learn-board_that_decides-12.png" alt="A night light. In the dark the photocell stops pulling the gate down.">

*A night light. In the dark the photocell stops pulling the gate down.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make it switch on at dusk

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/learn-board_that_decides-12-b.png" alt="The same circuit, solved">

</details>

The resistor and the [photocell](Photocell-LDR) share the 5 V, like two lamps in a row. In daylight the photocell is the smaller of the two and the gate stays low. In the dark it becomes the larger, and the gate rises.

Swap the photocell for a [thermistor](Thermistor-NTC) and it is a thermostat. Swap the LED for a [relay](Relay) and it switches a machine.

## See also

| | |
|---|---|
| **[N-MOSFET](N-MOSFET)** | A switch worked by voltage. High on the gate closes it to ground. |
| **[Photocell (LDR)](Photocell-LDR)** | Its resistance falls in the light. Tells day from night. |
| **[Boards that notice things](Boards-that-notice-things)** | Heat, dark, noise, speed and iron. Five boards that are ready in the drafting table. |
