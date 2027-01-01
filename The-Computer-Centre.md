[Machines to print](Machines-to-print) › The workshop

**Three Voltaic-65s on one cable. One watches the grid, one runs the machines, and one keeps the programs of both on a drum.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-network-10.png" alt="The Computer Centre, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-network-10-b.png" alt="The Computer Centre, opened">

</details>

One computer can't look at everything at once. Here two share the work, and a third remembers it for them. The hall has their three screens side by side, with the cable strung over them on insulators. Behind the wall stands the plant.

1. `/place template voltaic:machines/network` puts it there with the door to the north. It is 25 blocks wide and 17 deep, and starts by itself.
2. The dynamos come up, and the two desks say `WAITING FOR THE STORE`. The store in the middle reads their programs off its drum. That takes a minute or two.
3. The **grid desk** on the left draws the amperes. The **works desk** on the right starts the lamps, the fan, the mill and the heater, one after another, and each time asks the grid desk first whether there is enough.

## Make some tea

The knife switch at the far left is for a kettle that no computer has a say in. Close it.

- The curve goes past the red line. The grid desk calls out: `TOO MUCH: 36 A AT 105 V`.
- The works desk reads that and switches off the heater, the last on its list. Lamps, fan and mill go on.
- It says `WAITS FOR 17 A`. Open the switch again, and the heater comes back by itself.

## At the keyboards

| Desk | Key | Does |
|---|---|---|
| Works | **1** to **4** | a machine off, or on again |
| Grid | **+** and **-** | how much the dynamos may give |
| both | **M** | writes a line to the other desk |
| both | Ctrl+C | stops the program. `LIST` shows it, `RUN` goes on |

What you have switched off stays off, even if the power goes: the works desk keeps that in the store.

> **Tip:** Take the store's power away while the desks are at work. They don't need it then. Take the grid desk's away, and the works desk says so and starts nothing more.

## Behind the wall

A way at either end leads to the plant.

| Place | There is |
|---|---|
| Switchboard | a breaker for each dynamo with a Display Link on it, which the [Meter Port](Meter-Port) of the grid desk reads, and a voltmeter |
| | a breaker for each machine, and under it a [solenoid switch](Solenoid-Switch) on a Redstone Link of the works desk's [Link Port](Link-Port). Motors start through a [resistor bank](Resistor-Bank) |
| Machines | two [dynamos](Dynamo) for the grid. A third turns slowly and gives the computers their twelve volts |
| | the fan, the mill, the heater, and the kettle |

Under the floor run the wires of the plant.

## Making it yours

- **Another program for a desk:** press Ctrl+C, change it, and `SAVE "*",1`. It starts with that from now on.
- **Something to play:** `LOAD "SNAKE",1` at either desk. `FILES 1` says what else there is.
- **One more computer:** two wires from any port's posts go on to the next [Network Port](Network-Port), and from that one to the next. Give it another number, and `TERMINAL` as its program.
- **Your own power station:** put a computer with a Meter Port there, take the cable to it, and let your factory `ASK` it.

## See also

| | |
|---|---|
| **[Computers on a cable](Computers-on-a-cable)** | Two wires join several Voltaic-65s. They send each other messages, read each other's numbers, and keep their programs on one drum. |
| **[Magnetic Drum](Magnetic-Drum)** | 32 kilobytes that stay without power, on the skin of a drum that a shaft turns. |
| **[The Voltaic Works](The-Voltaic-Works)** | A whole factory, run by its own computer: river and steam power, four production cells, a warehouse, and a control room. |
