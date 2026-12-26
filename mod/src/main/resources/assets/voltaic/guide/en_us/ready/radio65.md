---
title: Voltaic-65 with a radio
group: sums
order: 5
icon: loop_aerial
summary: The computer hall with a mast on its roof. It talks to other computers, and gives orders to an outpost.
tags: computer, radio, wireless, basic, station, send, message, network, remote, voltaic-65, mast
see: ready/outpost, computers/radio, ready/voltaic65
---
```machine
file: radio65
room: 5, 3, 4, 7, 7
yaw: 38
```

The hall of the [Voltaic-65](guide:ready/voltaic65), with a radio in the cabinet by the door that has free slots there. All else is the same, so its page is the one to read for a walk through it.

## Talk to somebody

1. Print this one, and some way off an [outpost](guide:ready/outpost) or a second one of these.
2. Throw the **knife switch** in the first cabinet on the left, and right-click the keyboard at the far end.
3. `LOAD RADIO`, then `RUN`. It asks for your station: `1`.
4. Press the key **2**, and type `STATUS`. The outpost answers with what is on: `2: OUT IN`.
5. Press **2** again and type `ON 1`. The lamp on the outpost lights.

With a second hall, give that one another number, 3 for example. Key **3** then calls it, and what you type appears on its screen. Key **0** calls everybody.

Your own programs do the same with a few words: see [Computers by radio](guide:computers/radio).

## The radio cabinet

| Board | Does |
|---|---|
| Radio Card, on the bus | a [serial port](guide:parts/serial_port) turns each letter into a row of bits, 450 a second, and back. A flip-flop interrupts the processor when somebody calls |
| Radio Sender | a [quartz](guide:parts/quartz) swings 2.25 million times a second. The bits set how strong it goes out: all of it, or a quarter. The red lamp says ON AIR |
| Radio Receiver | a tuned circuit, a [JFET](guide:parts/jfet), and two [crystals](guide:parts/crystal) that turn the carrier's strength back into bits |

The needle on the sender shows what goes up the mast. Both boards have a **TUNE** knob, set for this mast. How to set them for another one is under [What it needs](guide:computers/radio).

> [!TIP]
> The masts are twelve blocks high. That carries 5,000 blocks, and 9,000 with a [relay](guide:ready/relay65) half way.
