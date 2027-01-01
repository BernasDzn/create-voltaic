[Machines to print](Machines-to-print) › Reckoning and games

**A hut to put between Voltaic-65s that are too far apart. It says again what it hears, and hands the answers back.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-relay65-10.png" alt="Relay for computers, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-relay65-10-b.png" alt="Relay for computers, opened">

</details>

Two computers with a radio reach each other over 5,000 blocks. Put this hut half way, and it is 9,000. It starts by itself, and nothing changes for the computers: the same programs, the same numbers, the same one frequency.

Its screen shows what goes through: `1: STATUS` is what station 1 said, `2 ANSWERS` that station 2 has it.

## How it does that

1. It hears a whole message, and waits a moment. If the one it is for answers by itself, the relay keeps quiet.
2. If not, it waits until the air is free and sends the same message again, with the first sender's number on it.
3. The answer comes back the same way.

The computer that sent the message hears the relay repeat it, and then waits longer for the answer before it tries again. `SENT` is still 1 only when the message has arrived.

It takes time: about four seconds for a short message and seven for a long one, instead of two and three and a half.

## More than one

A second relay beyond the first adds another 4,500 blocks. Each says a message once, and knows it again when the other one's echo comes back. Two of them in reach of the same computers do no harm either, but help nobody.

> **Note:** It works while its place in the world is loaded. When nobody is near, an operator can keep it so with `/forceload add` at its coordinates.

## Any computer can

The hut is the [outpost](The-outpost) without its Inputs and Outputs, and with another [EPROM](32-KB-EPROM-VT27256) in the Program Card. Write `RELAY` on the EPROM of a [Voltaic-65 with a radio](Voltaic-65-with-a-radio), at the [drafting table](Drafting-Table), and that computer is one. In its BASIC, `STATION 0` turns the relay on, and any other number makes it an ordinary station. `HEARD$` and `FROM` give what passes through.

## See also

| | |
|---|---|
| **[Computers by radio](Computers-by-radio)** | STATION, SEND and HEARD$: one Voltaic-65 tells another something, a thousand blocks away. |
| **[The outpost](The-outpost)** | A hut with a small Voltaic-65 for a far place. It reports by radio what happens there, and switches what you tell it to. |
| **[How far it reaches](How-far-it-reaches)** | How a signal fades with distance, how far each radio gets, and what to do about it. |
