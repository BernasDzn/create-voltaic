[Computers](Computers) › Using one

**Eight wires out, eight in, and a program between them.**

The Voltaic-65 has two boards for the world outside: **Outputs** and **Inputs**. Their posts are free for your wires. For more than a machine or two, take the [three ports](A-factory-that-runs-itself) instead: they need no wires, and they know your stock.

| Word | Does |
|---|---|
| `OUT 3,1` | switches output 3 on, `OUT 3,0` off again |
| `OUT 5` | sets all eight at once: outputs 1 and 3, as 5 is 1 + 4 |
| `IN(2)` | 1 if input 2 is high, else 0 |
| `IN(0)` | all eight at once |

An output stays as it is until it is set again, also when the program ends. `LOAD PANEL` shows all sixteen, and the keys 1 to 8 switch the outputs.

## Out

An output is at 5 V when it is on, and gives a few milliamps. That is a signal and no power:

- **To redstone**: a comparator on the Outputs board gives a strong signal while output 1 is on. For another one, plug a small board for 5 V into a free slot, with nothing on it but VCC, GND and an OUT pin that you name `OUT 2`. Pins of one name are [one wire on the bus](Backplane-and-Bus-Duct), so a comparator on that board reads output 2.
- **To a machine**: from redstone, a [solenoid switch](Solenoid-Switch) or a clutch does the rest.
- **To another board**: from post to post.

## In

An input is high from about 3 V, and 5 V is right for it. Give it a switch from the 5 V supply, the output of a board that runs on 5 V, or a [comparator chip](Dual-comparator-VT393) that watches something. Every input also has a small switch on the board, for trying things out. The post has the last word.

A [sensor board](Boards-that-notice-things) runs on 12 V, and that is too much. Send its signal through 10 kΩ, with 10 kΩ more to ground behind it, or take it by redstone.

**Redstone** goes in without a wire: a signal on the Inputs board closes input 8.

## A program for it

Output 1 opens a chute over the rails, and input 1 tells that a train stands under it.

```
10 REM FILL EVERY TRAIN FOR FIVE SECONDS
20 IF IN(1)=0 THEN WAIT 4:GOTO 20
30 N=N+1:PRINT "TRAIN ";N
40 OUT 1,1:WAIT 80:OUT 1,0
50 IF IN(1)=1 THEN WAIT 4:GOTO 50
60 GOTO 20
```

The `WAIT 4` in lines 20 and 50 has it look four times a second. It rests in between, and so does the server.

> **Tip:** It goes on where it was when the world is opened again. If the power fails, it starts with `READY.` and an empty memory, with all outputs off. Think of what your machines do then.

## See also

| | |
|---|---|
| **[A factory that runs itself](A-factory-that-runs-itself)** | Three ports with which a program reads every gauge, throws every switch, and orders from your warehouse. What a computer is for. |
| **[Redstone](Redstone)** | Which blocks obey a signal, and which give one. |
| **[Solenoid Switch](Solenoid-Switch)** | Closed while it gets a redstone signal. Where redstone meets the wires. |
