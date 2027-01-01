[Computers](Computers) › Using one

**Two wires join several Voltaic-65s. They send each other messages, read each other's numbers, and keep their programs on one drum.**

One computer can watch the power, another run the machines, and a third keep the programs and the book for all of them. Each has a [Network Port](Network-Port) on its bus, and two wires go from port to port. The [Computer Centre](The-Computer-Centre) shows it at work.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-network-12.png" alt="network_port, magnetic_drum">

**Against radio:** a cable needs no aerial, is ten times as fast, and lets one computer look something up in another without disturbing its program. It ends where the wires end. For a mine far away take [radio](Computers-by-radio). A computer can have both.

## Messages

| Word | Does |
|---|---|
| `SEND 2,"HELLO"` | sends a text of up to 47 letters to station 2; station 0 is everybody |
| `SENT` | 1 if it got there |
| `HEARD$`, `FROM` | the oldest message that came in, or `""`, and whose it was |

A station's number is set on its port. `SEND` tries the cable first. If nobody answers there and the computer has a radio, it calls by radio, so a program needn't know which way another is reached.

## Numbers for all to see

| Word | Does |
|---|---|
| `SHARE 1,METER(1)` | puts a number up on place 1 of 32 |
| `ASK 2` | fetches all 32 of station 2; `SENT` says whether it answered |
| `SHARED(1)` | the first of those fetched last |

Station 2 notices nothing of being asked: the port answers by itself, out of its own memory. This is how one computer reads the gauges of another. At the power station:

```
10 SHARE 1,METER(1):SHARE 2,METER(2)
20 WAIT 8:GOTO 10
```

And at the works, which start nothing heavy while the grid is short of volts:

```
10 ASK 2:IF SENT=0 THEN LINK 1,0:GOTO 30
20 IF SHARED(1)<105 THEN LINK 1,0 ELSE LINK 1,15
30 WAIT 16:GOTO 10
```

Always look at `SENT`. If the other one has no power, `SHARED` still holds what it said last.

## Programs and notes in one place

A **store** is a small Voltaic-65 that does nothing but look after a [Magnetic Drum](Magnetic-Drum). Say which station it is, behind the name:

| Word | Does |
|---|---|
| `SAVE "SNAKE",1` | keeps your program there |
| `LOAD "SNAKE",1` | fetches it |
| `FILES 1` | says what there is, and how much room |
| `KILL "SNAKE",1` | throws it away |
| `KEEP 5,"PUMP OFF"` | keeps a line of text in the store, on place 5 of 96. That one is always station 1 |
| `KEPT$(5)` | what is there now, whoever put it there |

What is kept stays without any power, so with `KEEP` a program finds its place again after the lights went out. `SENT` says whether the store did it.

| It says | when |
|---|---|
| `NO ANSWER. TRY AGAIN` | nobody has that number, or it is off |
| `THERE IS NO SUCH FILE` | look with `FILES 1` |
| `ITS DRUM STANDS STILL` | it turns slower than 16 RPM |
| `ITS DRUM IS FULL` | `KILL` something |

## Building a store

It takes the boards of any [Voltaic-65](Building-your-own): power, clock, processor, memory and program. Write `STORE` on the [EPROM](32-KB-EPROM-VT27256) of the program card. Put a Network Port and a Magnetic Drum on the bus, and turn the drum. It needs no keyboard, and if it has a screen, it writes there what it is asked for.

## Computers that start by themselves

With `TERMINAL` on its EPROM, a computer asks the store for its program as soon as it has power, and runs it. Station 2 gets `DESK2`, station 3 gets `DESK3`. To give it one, sit down at it, press Ctrl+C, write the program, and type `SAVE "*",1`: the star is its own name. All your machines' programs are then on one drum, and a power cut costs you nothing.

> **Tip:** Several computers that all work without a pause can slow a server down. One that waits costs it next to nothing. So put a `WAIT` in every loop. The store waits all by itself.

## See also

| | |
|---|---|
| **[The Computer Centre](The-Computer-Centre)** | Three Voltaic-65s on one cable. One watches the grid, one runs the machines, and one keeps the programs of both on a drum. |
| **[Network Port](Network-Port)** | Joins a computer to others with two wires. It sends, listens and answers by itself. |
| **[Magnetic Drum](Magnetic-Drum)** | 32 kilobytes that stay without power, on the skin of a drum that a shaft turns. |
| **[Computers by radio](Computers-by-radio)** | STATION, SEND and HEARD$: one Voltaic-65 tells another something, a thousand blocks away. |
