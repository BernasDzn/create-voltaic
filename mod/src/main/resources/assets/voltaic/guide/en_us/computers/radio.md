---
title: Computers by radio
group: use
order: 6
icon: loop_aerial
summary: STATION, SEND and HEARD$: one Voltaic-65 tells another something, a thousand blocks away.
tags: radio, wireless, network, message, station, send, heard, from, sent, remote, outpost, telemetry, modem, packet, control
see: ready/radio65, ready/outpost, ready/relay65, radio/range, computers/network
---
Two computers with a radio talk to each other over 5,000 blocks, and further with a [relay](guide:ready/relay65) between them. One can stand at your mine and report, and do what the one at home tells it.

To try it, print the [Voltaic-65 with a radio](guide:ready/radio65) and, some way off, the [outpost](guide:ready/outpost). Then `LOAD RADIO` and `RUN`.

## The words

| Word | Does |
|---|---|
| `STATION 1` | gives this computer its number, 1 to 255. From now on it hears what is sent to it |
| `SEND 2,"HELLO"` | sends a text to station 2 |
| `SENT` | 1 if station 2 has it, 0 if it never answered |
| `HEARD$` | the oldest message that came in, or `""` |
| `FROM` | the station that sent it, or 0 if there was none |
| `SEND 0,"HELLO"` | sends to everybody. Nobody answers, so `SENT` is 1 as soon as it is out |

Every computer needs a **number of its own**. All of them are on one frequency, like people in one room: before it sends, each waits until nobody else does.

You don't have to wait for a message. The carrier interrupts whatever the program is doing, the computer listens, and goes on where it was. Up to seven messages wait for `HEARD$`; when there are more, whoever sends the next gets no answer and tries again.

If they stand close enough for a wire, a [cable](guide:computers/network) is faster and can do more.

## A program for each end

At the mine, a switch on input 1 says that the chest is full:

```
10 STATION 2:OLD=0
20 A=IN(1):IF A=OLD THEN 50
30 OLD=A:IF A=1 THEN SEND 1,"FULL" ELSE SEND 1,"ROOM AGAIN"
40 PRINT "TOLD: ";SENT
50 A$=HEARD$:IF A$="STOP" THEN OUT 1,0
60 IF A$="GO" THEN OUT 1,1
70 WAIT 1:GOTO 20
```

At home, everything it says appears on the screen, and the keys G and S start and stop the drill:

```
10 STATION 1
20 A$=HEARD$:IF FROM THEN PRINT FROM;": ";A$
30 K$=KEY$:IF K$="G" THEN SEND 2,"GO"
40 IF K$="S" THEN SEND 2,"STOP"
50 WAIT 1:GOTO 20
```

Read `HEARD$` first and `FROM` after it: `HEARD$` takes the message, and `FROM` says whose that was. For numbers, send `STR$(N)` and take `VAL(A$)` at the other end. A text has up to 47 letters.

## How long it takes

It sends 45 letters a second. A short message and its answer take about a second and a half, and nothing else happens in the program meanwhile. If no answer comes, the computer sends again, up to five times, and only then is `SENT` 0.

> [!NOTE]
> A far computer runs only while its place in the world is loaded. When you are not there, an operator can keep it so with `/forceload add` at its coordinates. On a busy server the computers with radios slow down together: a message takes longer, and arrives.

## What it needs

Three boards, all in the drafting table's saved layouts under *Machines*:

- The **Radio Card** goes into a free slot of the [backplane](guide:computers/backplane).
- The **Radio Sender** and the **Radio Receiver** stand beside it, on 12 V. They are no computer boards and stay off the backplane. Join the posts of the same name: SEND and TALK to the Sender, HUSH, SOUND and HEARD to the Receiver, and the ground of all.
- Both share one [aerial](guide:radio/aerials), a mast of twelve blocks with a wire down from its top, and one [earth stake](item:voltaic:earth_stake). Give each of the two boards **its own wire** to both.

The knobs of the two boards are tuned for the mast they stand under in the machines. For another one:

1. Send something long, `10 SEND 0,"ABCDEFGHIJKLMNOPQRSTUVWXYZ":GOTO 10`, and turn the Sender's **TUNE** until its needle stands highest.
2. While that computer goes on sending, turn the Receiver's **TUNE** at the other end to the middle of where its messages arrive.

> [!NOTE]
> The Radio Card sits at $9000, where [Card of Your Own](guide:computers/own_cards) is too. One computer can have one of them, not both.
