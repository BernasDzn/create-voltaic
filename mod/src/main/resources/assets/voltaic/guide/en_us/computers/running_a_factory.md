---
title: A factory that runs itself
group: use
order: 4
icon: stock_port
summary: Three ports with which a program reads every gauge, throws every switch, and orders from your warehouse. What a computer is for.
tags: factory, automation, stock, keep, order, autocraft, meter, link, dashboard, control room, plc, scada, monitor, why
see: ready/factory, computers/meter_port, computers/link_port, computers/stock_port
---
Redstone can stop a machine when a chest is full. It can't decide which of six things the press should make next, wait with the heavy motors until the boiler is up, or write down why the mixer stopped last night. That takes something that counts, compares and remembers.

```view
block: meter_port[facing=south], link_port[facing=south], stock_port[facing=south]
```

| Block | A program can | Word |
|---|---|---|
| [Meter Port](guide:computers/meter_port) | read whatever a Display Link shows | `METER(1)`, `METER$(1)` |
| [Link Port](guide:computers/link_port) | send and hear on 16 Redstone Links | `LINK 1,15`, `LINK(5)` |
| [Stock Port](guide:computers/stock_port) | count your stock, and have it sent where it is needed | `STOCK("IRON INGOT")`, `ORDER 32,"IRON INGOT","PRESS"` |

They plug in beside the boards of any computer, and none of them needs a wire. Print the [Voltaic Works](guide:ready/factory) to see it all at work: a factory with four cells, its own power, and a big screen that shows what it does.

## Always enough sheets

The least of it is ten lines long. A press has a [funnel](item:create:brass_funnel) that takes packages for PRESS off the belt, and channel 1 switches its motor. This keeps 64 iron sheets and 32 copper ones, and lets the press rest when both are there.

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

Eight gauges on the screen, a second apart. See [Pictures and games](guide:computers/pictures) for colours and bars.

## If something goes wrong

- Have the program look at the amperes of a motor it has switched on. If there are none, its breaker is open: `PRINT` that, and send 15 on the channel of a Redstone Link beside the breaker. That closes it again.
- Order a little at a time. What is on the belt can't be called back.
- A program in a [program memory](guide:parts/eprom) can start by itself when the power comes on. The one that runs the Voltaic Works does. Yours, from tape, needs you to type `RUN`.
