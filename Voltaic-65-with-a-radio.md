[Machines to print](Machines-to-print) › Reckoning and games

**The computer hall with a mast on its roof. It talks to other computers, and gives orders to an outpost.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-radio65-10.png" alt="Voltaic-65 with a radio, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-radio65-10-b.png" alt="Voltaic-65 with a radio, opened">

</details>

The hall of the [Voltaic-65](The-Voltaic-65-computer), with a radio in the cabinet by the door that has free slots there. All else is the same, so its page is the one to read for a walk through it.

## Talk to somebody

1. Print this one, and some way off an [outpost](The-outpost) or a second one of these.
2. Throw the **knife switch** in the first cabinet on the left, and right-click the keyboard at the far end.
3. `LOAD RADIO`, then `RUN`. It asks for your station: `1`.
4. Press the key **2**, and type `STATUS`. The outpost answers with what is on: `2: OUT IN`.
5. Press **2** again and type `ON 1`. The lamp on the outpost lights.

With a second hall, give that one another number, 3 for example. Key **3** then calls it, and what you type appears on its screen. Key **0** calls everybody.

Your own programs do the same with a few words: see [Computers by radio](Computers-by-radio).

## The radio cabinet

| Board | Does |
|---|---|
| Radio Card, on the bus | a [serial port](Serial-port-VT6850) turns each letter into a row of bits, 450 a second, and back. A flip-flop interrupts the processor when somebody calls |
| Radio Sender | a [quartz](Quartz-crystal) swings 2.25 million times a second. The bits set how strong it goes out: all of it, or a quarter. The red lamp says ON AIR |
| Radio Receiver | a tuned circuit, a [JFET](Junction-FET), and two [crystals](Crystal-detector) that turn the carrier's strength back into bits |

The needle on the sender shows what goes up the mast. Both boards have a **TUNE** knob, set for this mast. How to set them for another one is under [What it needs](Computers-by-radio).

> **Tip:** The masts are twelve blocks high. That carries 5,000 blocks, and 9,000 with a [relay](Relay-for-computers) half way.

## See also

| | |
|---|---|
| **[The outpost](The-outpost)** | A hut with a small Voltaic-65 for a far place. It reports by radio what happens there, and switches what you tell it to. |
| **[Computers by radio](Computers-by-radio)** | STATION, SEND and HEARD$: one Voltaic-65 tells another something, a thousand blocks away. |
| **[The Voltaic-65 computer](The-Voltaic-65-computer)** | A home computer you can walk into: screen, keyboard, BASIC, tape, and eight wires each way to your factory. |
