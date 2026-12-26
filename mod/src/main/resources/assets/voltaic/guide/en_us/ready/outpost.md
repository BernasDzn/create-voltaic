---
title: The outpost
group: sums
order: 6
icon: create:item_vault
summary: A hut with a small Voltaic-65 for a far place. It reports by radio what happens there, and switches what you tell it to.
tags: radio, remote, computer, telemetry, control, station, mine, sensor, wireless, voltaic-65, far, relay
see: ready/radio65, computers/radio, computers/factory
---
```machine
file: outpost
yaw: 30
```

Put it at your mine, your farm or the end of your railway. It starts by itself and is station 2. Whatever you type at a [Voltaic-65 with a radio](guide:ready/radio65), it does:

| Order | Does |
|---|---|
| `ON 1` to `ON 8` | switches one of its eight outputs on |
| `OFF 1` to `OFF 8` | and off |
| `STATUS` | switches nothing, only asks |

After each it answers with all that is on, such as `OUT 1 3 IN 8`. And when one of its eight inputs changes, it reports without being asked: `IN 8 IS ON`. It tells station 1, or whoever gave the last order.

To see it, send `ON 1`: the lamp on the hut's side lights. Then throw the lever beside its keyboard, which is input 8, and read the screen at home.

## Putting it to work

The two boards at the lower left are the [Outputs and Inputs](guide:computers/factory) of every Voltaic-65. Their posts are free for your wires, and a comparator on the Outputs board gives output 1 as redstone, which is what lights the lamp. Take the lamp away and lead that to a clutch, a [solenoid switch](item:voltaic:solenoid_switch) or a door.

An input is on when it gets 5 V, when its small switch on the board is up, or for input 8, when the board gets redstone.

## More than one

Each needs a number of its own. Sit down at its keyboard:

1. Press Ctrl+C, and `LIST 20`.
2. Change both 2s in `STATION 2` to a 3, and press Return on that line. Then `RUN`.

It keeps that as long as it has power. To give it another program altogether, type one, or bring it on [tape](guide:computers/tape) with a Tape card and a recorder.

> [!NOTE]
> It works while its place in the world is loaded. When nobody is near, an operator can keep it so with `/forceload add` at its coordinates.

## Too far away?

It answers from up to 5,000 blocks. For more, put a [relay](guide:ready/relay65) half way.

## Inside

It is the [Voltaic-65](guide:ready/voltaic65) without the hall: the same boards, a program of its own in the [EPROM](guide:parts/eprom), and the [radio](guide:ready/radio65) on the right. One source of 12 V feeds all of it, through a **Regulator Card** for the 5 V of the chips.
