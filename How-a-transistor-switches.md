[How electricity works](How-electricity-works) › Signals

**A small signal works a large one. As a switch it is fully on or fully off, as an amplifier it is somewhere between.**

Two families, one idea:

| | Worked by | On at | Good for |
|---|---|---|---|
| [MOSFET](N-MOSFET) | **voltage** on the gate, no current | a few volts | switching, logic |
| [Bipolar](NPN-transistor) | **current** into the base | 0.65 V | amplifying, small loads |
| [Valve](Triode) | negative voltage on the grid | conducts until held back | high voltages, radio |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/principles-transistors-18.png" alt="Fully off or fully on, the transistor stays cool. In between it takes half the voltage and half the current, and gets hot.">

*Fully off or fully on, the transistor stays cool. In between it takes half the voltage and half the current, and gets hot.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Find the setting where the transistor gets hottest

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/principles-transistors-18-b.png" alt="The same circuit, solved">

</details>

**As a switch**, go quickly from one end to the other and don't stop between. Fully on there is current but no voltage across it; fully off, voltage but no current. Either way hardly any watts.

**As an amplifier**, sit it halfway on purpose. A tenth of a volt at the input then swings the output by volts, up and down, upside down.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/principles-transistors-45.png" alt="Flat, steep, flat. A switch lives on the flats, an amplifier on the slope.">

*Flat, steep, flat. A switch lives on the flats, an amplifier on the slope.*

## See also

| | |
|---|---|
| **[N-MOSFET](N-MOSFET)** | A switch worked by voltage. High on the gate closes it to ground. |
| **[NPN transistor](NPN-transistor)** | A small current into the base lets a hundred times as much through the collector. |
| **[Triode](Triode)** | The first amplifier: a hot wire, a plate and a grid between them that holds the current back. |
| **[Feedback](Feedback)** | Let a machine see what it does. The other way round, let it egg itself on. |
