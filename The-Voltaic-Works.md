[Machines to print](Machines-to-print) › The workshop

**A whole factory, run by its own computer: river and steam power, four production cells, a warehouse, and a control room.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-factory-10.png" alt="The Voltaic Works, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-factory-10-b.png" alt="The Voltaic Works, opened">

</details>

Raw metal and charcoal go in. The computer has ingots, sheets and brass made of them, as much of each as you say, and nobody has to switch anything on. It is 70 blocks long and 30 deep, and it wants flat ground. One of them is enough for 256 blocks around: two would hear each other's Redstone Links.

## Place it and watch

1. `/place template voltaic:machines/factory`, with the door to the north. An operator can do that. Or print its schematic. Then the warehouse is empty, and you pour the water yourself: into the gutter above the water wheels, and into the trough under the floor beside the refinery.
2. Go up the steps and turn left into the **control room**. The river wheels make power at once, and the computer loads its program from its own memory. After a minute the big screen has its first numbers.
3. It orders charcoal for the boiler. When steam is up, it starts the crusher, then the refinery, the press and the mixer, one after the other, so that their motors don't all pull at once.
4. Look through the windows under the screen: packages ride the front belt to the cell whose name is on them, and what is made comes back on the other.

## At the keyboard

| Key | Does |
|---|---|
| arrows | choose a thing |
| **+** and **-** | keep more of it, or less |
| **T** | have 64 of it brought to the **COUNTER**, the barrel behind the first funnel on the belt |
| **1** to **4** | a cell off, and on again. That also closes its breaker if it tripped |
| **L** | the hall's lamps |
| Ctrl+C | stops the program. `RUN` goes on, and `LIST` shows you how it is done |

Bring ore, charcoal or anything else to the **warehouse**: right-click the funnel on it with a stack in your hand.

## The building

| Room | There is |
|---|---|
| Control room | five cabinets: power, processor, memory, five free slots beside the port for a cable, and the [three ports](A-factory-that-runs-itself). Under the glass runs the bus |
| Switch room | batteries, and a breaker with a meter for everything that leaves here |
| Power house | the river's two dynamos, and one steam engine with a [station dynamo](Station-Dynamo) |
| Hall | the warehouse, then PRESS, MIXER, CRUSHER and REFINERY between the two belts |

**The river** gives 120 V for all that has to run always: belts, lamps, press and batteries. A second dynamo on the same wheels turns slowly and makes the 14 V that the computer lives on. So it starts by itself, with nothing from outside.

**Steam** drives the heavy cells. The computer sets the big dynamo's field through a [resistor bank](Resistor-Bank) and keeps it near 125 V. When no heavy cell has work, it orders no more charcoal, and the fire burns down.

## Try this

- Open the **main switch** in the first cabinet. Without the computer there are no signals, and the cells stop. Close it, and all of it starts again.
- Trip a breaker by hand. The screen says which cell it was. Press its number, and it goes on.
- Set the sheets to 0 and the ingots to 320, and see what it does first.

## From another computer

Under the sign CABLE on the outer wall, some twenty blocks to the left of the stairs, are two insulators. Take two wires from there to the [Network Port](Network-Port) of any other computer, such as one in the [Computer Centre](The-Computer-Centre). The factory is **station 4**, and after `ASK 4` you have:

| | |
|---|---|
| `SHARED(1)` to `SHARED(4)` | the amperes of its four cells |
| `SHARED(5)`, `SHARED(8)` | the volts of the house, and how full the batteries are |
| `SHARED(9)` to `SHARED(11)` | steam: volts, amperes, RPM |
| `SHARED(14)` to `SHARED(17)` | iron in stock: raw, crushed, ingots, sheets |
| `SHARED(18)`, `SHARED(22)` and on | the same for copper and zinc |
| `SHARED(26)`, `SHARED(28)`, `SHARED(29)` | charcoal, brass ingots, brass sheets |

`SEND 4,"3"` does what key 3 does there, and so do the other keys. A longer text appears in its book.

## Making it yours

- The program is plain BASIC. Stop it, `LIST 2050` shows what is made where and how much of it, and a [tape](Programs-on-tape) keeps your own version once you put a tape board in a free slot.
- Every cell is a funnel with a package filter, a packager that unpacks, a machine and a [solenoid switch](Solenoid-Switch) on a Redstone Link. Copy one for a cell of your own.
- To run it off your own grid, bring 120 V to the switch room.
- Leave it as long as you like. When you come back, or load the world again, it goes on where it was.

> **Note:** The computer thinks all the time here, and costs the server more than one that waits for a key. If your game slows down, turn down the knob on its clock board.

## See also

| | |
|---|---|
| **[A factory that runs itself](A-factory-that-runs-itself)** | Three ports with which a program reads every gauge, throws every switch, and orders from your warehouse. What a computer is for. |
| **[Stock Port](Stock-Port)** | A clerk at your warehouse: a program asks it how much there is of a thing, and orders it to an address. |
| **[The Voltaic-65 computer](The-Voltaic-65-computer)** | A home computer you can walk into: screen, keyboard, BASIC, tape, and eight wires each way to your factory. |
| **[The Computer Centre](The-Computer-Centre)** | Three Voltaic-65s on one cable. One watches the grid, one runs the machines, and one keeps the programs of both on a drum. |
