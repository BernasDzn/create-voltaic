[Computers](Computers) › Using one

**Three ports with which a program reads every gauge, throws every switch, and orders from your warehouse. What a computer is for.**

Redstone can stop a machine when a chest is full. It can't decide which of six things the press should make next, wait with the heavy motors until the boiler is up, or write down why the mixer stopped last night. That takes something that counts, compares and remembers.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-running_a_factory-12.png" alt="meter_port, link_port, stock_port">

| Block | A program can | Word |
|---|---|---|
| [Meter Port](Meter-Port) | read whatever a Display Link shows | `METER(1)`, `METER$(1)` |
| [Link Port](Link-Port) | send and hear on 16 Redstone Links | `LINK 1,15`, `LINK(5)` |
| [Stock Port](Stock-Port) | count your stock, and have it sent where it is needed | `STOCK("IRON INGOT")`, `ORDER 32,"IRON INGOT","PRESS"` |

They plug in beside the boards of any computer, and none of them needs a wire. Print the [Voltaic Works](The-Voltaic-Works) to see it all at work: a factory with four cells, its own power, and a big screen that shows what it does.

## Always enough sheets

The least of it is ten lines long. A press has a funnel that takes packages for PRESS off the belt, and channel 1 switches its motor. This keeps 64 iron sheets and 32 copper ones, and lets the press rest when both are there.

```
10 DATA 64,"IRON", 32,"COPPER"
20 RESTORE:BUSY=0
30 FOR I=1 TO 2:READ N,A$
40 M=N-STOCK(A$+" SHEET"):PRINT A$;" ";M
50 IF M>16 THEN M=16
60 IF M>0 THEN ORDER M,A$+" INGOT","PRESS":BUSY=BUSY+SENT
70 NEXT
80 LINK 1,(BUSY>0)*-15
90 WAIT 480:GOTO 20
```

Line 90 waits half a minute, so that what was ordered is made before it counts again. Better still, let the cell say when it is done: a comparator on its barrel, a Redstone Link, and `IF LINK(5)>0 THEN` wait on.

## A thing to look at

```
10 CLS:FOR I=1 TO 8:AT 0,I*2
20 IF METER$(I)>"" THEN PRINT I,METER$(I);"      "
30 NEXT:WAIT 16:GOTO 10
```

Eight gauges on the screen, a second apart. See [Pictures and games](Pictures-and-games) for colours and bars.

## If something goes wrong

- Have the program look at the amperes of a motor it has switched on. If there are none, its breaker is open: `PRINT` that, and send 15 on the channel of a Redstone Link beside the breaker. That closes it again.
- Order a little at a time. What is on the belt can't be called back.
- A program in a [program memory](32-KB-EPROM-VT27256) can start by itself when the power comes on. The one that runs the Voltaic Works does. Yours, from tape, needs you to type `RUN`.

## See also

| | |
|---|---|
| **[The Voltaic Works](The-Voltaic-Works)** | A whole factory, run by its own computer: river and steam power, four production cells, a warehouse, and a control room. |
| **[Meter Port](Meter-Port)** | Display Links write on it, and a program reads it: any number that Create or this mod can show. |
| **[Link Port](Link-Port)** | Sixteen Redstone Links in one block, for a program to send on and to hear. |
| **[Stock Port](Stock-Port)** | A clerk at your warehouse: a program asks it how much there is of a thing, and orders it to an address. |
