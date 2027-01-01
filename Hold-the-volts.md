[Challenges](Challenges) › Power

**A generator whose lamps don't dip when the heater comes on.**

Switch a heater on beside a lamp, and the lamp goes dim. The dynamo pushes more current through its own copper, loses volts there, and with them some of its field. Something has to turn the field up again.

**Change the load, and not the voltage.**

- [ ] A generator's load has changed by 5 A or more
- [ ] Its volts came to rest within 4 % each time

<!-- or the next list runs into this one -->

- Give it a load that changes by **5 A or more**: a [heater](Electric-Heater) on a switch takes 17 A at 120 V. Hold right-click on it and drag to turn it down.
- Throw the switch, and wait a few seconds until the volts are still. Both settings must be seen within half a minute.
- A dip on the way is fine. It counts where the volts come to rest.
- A [Voltage Regulator](Voltage-Regulator) has a stack of carbon discs in the dynamo's field, and squeezes it as the volts fall. Turn the shaft a little faster than needed, so that it has something to give: 140 to 160 RPM.
- The shaft must have the power: 5 A at 120 V are 600 SU, and the whole heater wants 2100.

<details><summary><b>Show me one that works</b></summary>


<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/challenges-steady-24.png" alt="The dynamo's F+ no longer goes to its own +, but through the regulator's pile.">

*The dynamo's F+ no longer goes to its own +, but through the regulator's pile.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Switch the heater on, and hold 116 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/challenges-steady-24-b.png" alt="The same circuit, solved">

</details>


</details>

## See also

| | |
|---|---|
| **[Voltage Regulator](Voltage-Regulator)** | Holds a generator's voltage steady by itself, whatever the load. |
| **[Dynamo](Dynamo)** | A small DC generator. Gives 120 V at 128 RPM and up to 20 A. |
| **[Feedback](Feedback)** | Let a machine see what it does. The other way round, let it egg itself on. |
