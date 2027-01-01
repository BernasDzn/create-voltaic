[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-relay.png" alt="Relay" width="320" align="right">

**A coil that pulls a switch over. Its contacts are a separate circuit.**

Its value is the coil's voltage. The coil has real resistance and inductance, and the [armature](Glossary#armature) takes a few milliseconds to come over, with a click.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-relay-16.png" alt="Press the button and the current moves from one LED to the other.">

*Press the button and the current moves from one LED to the other.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make it switch over

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-relay-16-b.png" alt="The same circuit, solved">

</details>

> **Important:** Put a [diode](Diode) across the coil when a transistor drives it, band to the +. The coil's kick kills transistors, and boards.

## Leads

| Lead | What it is for |
|---|---|
| **+** | The coil. |
| **-** | The coil's other end. Either way round. |
| **COM** | The moving contact. |
| **NO** | Normally open. Joined to COM while the coil pulls. |
| **NC** | Normally closed. Joined to COM while it doesn't. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-relay-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | [Light Copper Wire](Wires), Iron Nugget, Copper Nugget, Glass Pane | Signal Relay |

## Used to make

[Control Cabinet](Control-Cabinet), DPDT Relay, [Line Selector](Line-Selector), [Outstation](Outstation)

## See also

| | |
|---|---|
| **[DPDT relay](DPDT-relay)** | One coil, two sets of contacts. |
| **[Optocoupler](Optocoupler)** | An LED shining on a transistor across a gap: a signal gets through, no current does. |
| **[Relay and Contactor](Relay-and-Contactor)** | A small current in the coil switches a big one through the contact. The two never touch. |
