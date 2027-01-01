[Machines to print](Machines-to-print) › Reckoning and games

**A home computer you can walk into: screen, keyboard, BASIC, tape, and eight wires each way to your factory.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voltaic65-10.png" alt="The Voltaic-65 computer, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voltaic65-10-b.png" alt="The Voltaic-65 computer, opened">

</details>

A small hall with the computer in its walls. Under the glass in the floor runs the bus, and each cabinet on the way has one job.

## Switch it on

1. Go up the steps and throw the **knife switch** in the first cabinet on the left.
2. Walk to the desk at the far end and right-click the keyboard.
3. It says `READY.` Type `PRINT 6*7` and press Return.
4. `LOAD SNAKE`, then `RUN`. Steer with the arrows. Ctrl+C stops it.

`LOAD` alone names the other programs, `HELP` the words it knows. [BASIC](BASIC) explains them.

## A walk through it

**On the left, what makes it run**

| Cabinet | Does |
|---|---|
| POWER | 5 volts for everything, with a switch and a meter |
| CLOCK | the beat. The **knob** sets it from 3,500 to 20,000 a second; hold right-click on it and drag. The button starts the computer over |
| PROCESSOR | above, lamps for what is on the bus: 16 for the address, 8 for the byte. Below, the [processor](8-Bit-processor-VT65C02) |
| MEMORY | on one board 32 KB for your programs, on the other 24 KB that hold BASIC |

**On the right, how it meets the world**

| Cabinet | Does |
|---|---|
| FREE SLOTS | room for six [boards of your own](Building-your-own), for the [ports](A-factory-that-runs-itself) that run a factory, or for a [radio](Voltaic-65-with-a-radio) |
| OUTPUTS | eight wires out. The first one lights the lamp beside it |
| INPUTS | eight wires in, each with a switch. The lever closes the eighth |
| TAPE | the recorder, for [keeping programs](Programs-on-tape). Put a tape on it: it is printed without one |

Try `OUT 1` and look at the lamp. Then throw the lever by the inputs and type `PRINT IN(8)`.

## Good to know

- At rest it costs the server very little: BASIC waits for a key with the processor asleep. Games and long sums take more, the more the higher the clock is set. If your game slows down, turn the knob back.
- It goes on where it was when the world is opened again.
- To run it on your own power, take the [creative source](Creative-DC-Supply) out. A **Regulator Card** in the Power Card's place wants 8 to 15 V and makes the 5 V itself: a [dynamo that turns slowly](Dynamo#feeding-the-field-yourself) gives them.

## Inside

Eleven boards, a screen, a keyboard and a bus between them. The processor alone is made of some 8,500 transistors, and it works through every one of its beats. Point at a chip in the **Circuit diagram** of the game's guide to see what each of its leads does.

## See also

| | |
|---|---|
| **[Computers](Computers)** | A home computer with a screen and a keyboard, programmed in BASIC. It plays games, and it can run your factory. |
| **[BASIC](BASIC)** | The language of the Voltaic-65: every word it knows, and what it says when something is wrong. |
| **[Voltaic-65 with a radio](Voltaic-65-with-a-radio)** | The computer hall with a mast on its roof. It talks to other computers, and gives orders to an outpost. |
| **[The Voltaic Works](The-Voltaic-Works)** | A whole factory, run by its own computer: river and steam power, four production cells, a warehouse, and a control room. |
