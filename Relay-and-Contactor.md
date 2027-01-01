[Wiring and protection](Wiring-and-protection) › Switches

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-relay.png" alt="Relay and Contactor" width="320" align="right">

**A small current in the coil switches a big one through the contact. The two never touch.**

| | Coil | Contact |
|---|---|---|
| Relay | 120 V DC, 3 W | 10 A |
| Contactor | 120 V DC, 30 W | 100 A |

Coil and contact can be on different circuits, voltages, even AC and DC. A push button can switch a 2400 V line from across the map.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-relay-24.png" alt="Two batteries, two circuits. A few milliamps on the left switch the lamp on the right.">

*Two batteries, two circuits. A few milliamps on the left switch the lamp on the right.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the lamp through the relay

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-relay-24-b.png" alt="The same circuit, solved">

</details>

- It pulls in at about 70 % of the coil's voltage and lets go at about 35 %. In between it stays where it was, so it never chatters.
- **Hold right-click on it and drag** to set the contact to **normally open**, **normally closed** or **cut-out**.
- A **cut-out** belongs between a dynamo and its battery. It closes only while its line side stands above its load side, and half an amp flowing back opens it. [How to wire one](A-battery-that-looks-after-itself).
- Overload the contact and it can **weld shut**. **Sneak-right-click with an empty hand** files it apart.
- It gives redstone 15 while pulled in. A comparator reads the coil current.

## Terminals

| Terminal | What it is for |
|---|---|
| **coil +** | The coil, 120 V DC. Bottom right. |
| **coil −** | The coil's return. Bottom left. |
| **line** | The contact, top right. It goes into one wire of the switched circuit. |
| **load** | The contact's other side, top left. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-relay-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Glass Pane, 2 × Copper Ingot, [Light Copper Wire](Wires), Smooth Stone Slab | Relay |
| Crafting | 2 × Copper Sheet, Relay, 2 × Iron Sheet, [Medium Copper Cable](Wires), 3 × Smooth Stone Slab | Contactor |

## See also

| | |
|---|---|
| **[Solenoid Switch](Solenoid-Switch)** | Closed while it gets a redstone signal. Where redstone meets the wires. |
| **[Relay](Relay)** | A coil that pulls a switch over. Its contacts are a separate circuit. |
