[Working with Create](Working-with-Create) › Together

**Which blocks obey a signal, and which give one.**

**These obey it**

| Block | A signal |
|---|---|
| Solenoid switch | closes it while it lasts |
| Circuit breaker | closes it on the rising edge |
| Resistor bank | shorts out sections, more with a stronger one |
| Capacitor bank | puts in one step for each quarter |
| Field controller | winds the output back to off |
| Board with a reed relay or key | closes the reed or the key |
| Creative sources | on and off, when Output is set to *Redstone* |

**A comparator reads**

| Block | It gives |
|---|---|
| Battery | the charge |
| Ammeter, voltmeter | the needle |
| Circuit breaker | how close it is to tripping |
| Earth leakage breaker | the leakage against its setting |
| Relay, contactor | the coil's current. The relay itself gives 15 while pulled in. |
| Synchroscope | 15 when in phase |
| Watt-hour meter | a pulse for each kilowatt-hour |
| Circuit board | the first OUT pin against the supply, or its panel meter |

Redstone Links work for all of them, so a control panel can be anywhere. With a [Link Port](Link-Port) it can be a computer.

## See also

| | |
|---|---|
| **[Solenoid Switch](Solenoid-Switch)** | Closed while it gets a redstone signal. Where redstone meets the wires. |
| **[Relay and Contactor](Relay-and-Contactor)** | A small current in the coil switches a big one through the contact. The two never touch. |
