[Radio and telephones](Radio-and-telephones) › Telephones

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-line_selector.png" alt="Line Selector" width="320" align="right">

**The switch of a telephone exchange. One for every telephone, side by side, and a 48 V battery.**

Every [telephone](Telephone) has a selector of its own. Those that stand **side by side or on top of each other, facing the same way**, are one exchange, and pass the battery and every line on to each other through their frames.

Click the left telephone to lift it, dial, and watch the left selector. When the other one rings, lift that.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-line_selector-19.png" alt="The voltage falls when you lift the handset, and jumps back up with every pulse of the dial.">

*The voltage falls when you lift the handset, and jumps back up with every pulse of the dial.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Put a call through

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-line_selector-19-b.png" alt="The same circuit, solved">

</details>

## An exchange of your own

1. Put up a selector for every telephone, in rows, with their backs free.
2. Bring 48 V to the battery terminals of one of them: four [Lead-Acid Batteries](Lead-Acid-Battery) in series. It still works on 35 V, when they are nearly flat.
3. Two wires from each selector's line terminals to its telephone. The thinnest will do: over twenty thousand blocks of it, half of the voice still arrives.

The first one is number 11, and each that you add gets the next free number. **Hold right-click on it and drag** for another one, 00 to 99. If a line has that number already, the two swap.

Two exchanges that you join by a selector between them become one. The larger keeps its numbers.

## What you see

| Part | Does |
|---|---|
| Lamp | the line is in use |
| Shaft with a wiper | goes up a step for each pulse of the first digit, then round for each of the second. Where it stands is the line it has found |
| Ten relays | click with every pulse. They see the handset go up, tell one digit from the next, test whether the line is free, ring it, and join the two |

All of it is relays and nothing else, as in the exchanges of a hundred years ago. When the caller hangs up, a relay lets go, then another, and the shaft falls back.

> **Note:** A handset that is left off its hook gets the engaged tone after half a minute, and after another half the exchange leaves that line alone until somebody hangs up.

## Terminals

| Terminal | What it is for |
|---|---|
| **line A** | To the telephone of this line. Either way round will do. |
| **line B** | The telephone's other wire. |
| **battery +** | 48 V, plus. One selector of an exchange is enough. |
| **battery −** | 48 V, minus. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/radio-line_selector-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Signal Relay, Shaft, Brass Casing, 2 × [Light Copper Wire](Wires), Cogwheel | Line Selector |

## See also

| | |
|---|---|
| **[Telephone](Telephone)** | Lift it, dial two digits, and somebody's bell rings. Two wires to an exchange are all it needs. |
| **[Telephone exchange](Telephone-exchange)** | Eight lines, two phone booths, and the relays and shafts that find the number behind the front. |
| **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
