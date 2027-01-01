[Machines to print](Machines-to-print) › Reckoning and games

**A hut with a small Voltaic-65 for a far place. It reports by radio what happens there, and switches what you tell it to.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-outpost-10.png" alt="The outpost, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-outpost-10-b.png" alt="The outpost, opened">

</details>

Put it at your mine, your farm or the end of your railway. It starts by itself and is station 2. Whatever you type at a [Voltaic-65 with a radio](Voltaic-65-with-a-radio), it does:

| Order | Does |
|---|---|
| `ON 1` to `ON 8` | switches one of its eight outputs on |
| `OFF 1` to `OFF 8` | and off |
| `STATUS` | switches nothing, only asks |

After each it answers with all that is on, such as `OUT 1 3 IN 8`. And when one of its eight inputs changes, it reports without being asked: `IN 8 IS ON`. It tells station 1, or whoever gave the last order.

To see it, send `ON 1`: the lamp on the hut's side lights. Then throw the lever beside its keyboard, which is input 8, and read the screen at home.

## Putting it to work

The two boards at the lower left are the [Outputs and Inputs](A-factory-on-wires) of every Voltaic-65. Their posts are free for your wires, and a comparator on the Outputs board gives output 1 as redstone, which is what lights the lamp. Take the lamp away and lead that to a clutch, a [solenoid switch](Solenoid-Switch) or a door.

An input is on when it gets 5 V, when its small switch on the board is up, or for input 8, when the board gets redstone.

## More than one

Each needs a number of its own. Sit down at its keyboard:

1. Press Ctrl+C, and `LIST 20`.
2. Change both 2s in `STATION 2` to a 3, and press Return on that line. Then `RUN`.

It keeps that as long as it has power. To give it another program altogether, type one, or bring it on [tape](Programs-on-tape) with a Tape card and a recorder.

> **Note:** It works while its place in the world is loaded. When nobody is near, an operator can keep it so with `/forceload add` at its coordinates.

## Too far away?

It answers from up to 5,000 blocks. For more, put a [relay](Relay-for-computers) half way.

## Inside

It is the [Voltaic-65](The-Voltaic-65-computer) without the hall: the same boards, a program of its own in the [EPROM](32-KB-EPROM-VT27256), and the [radio](Voltaic-65-with-a-radio) on the right. One source of 12 V feeds all of it, through a **Regulator Card** for the 5 V of the chips.

## See also

| | |
|---|---|
| **[Voltaic-65 with a radio](Voltaic-65-with-a-radio)** | The computer hall with a mast on its roof. It talks to other computers, and gives orders to an outpost. |
| **[Computers by radio](Computers-by-radio)** | STATION, SEND and HEARD$: one Voltaic-65 tells another something, a thousand blocks away. |
| **[A factory on wires](A-factory-on-wires)** | Eight wires out, eight in, and a program between them. |
