---
title: The Voltaic-65 computer
group: sums
order: 0
icon: keyboard
summary: A home computer you can walk into: screen, keyboard, BASIC, tape, and eight wires each way to your factory.
tags: computer, basic, cpu, 6502, commodore, game, snake, processor, programmable, hall, walk, terminal
see: computers/index, computers/basic, ready/radio65, ready/factory
---
```machine
file: voltaic65
room: 5, 3, 4, 7, 7
yaw: 38
```

A small hall with the computer in its walls. Under the glass in the floor runs the bus, and each cabinet on the way has one job.

## Switch it on

1. Go up the steps and throw the **knife switch** in the first cabinet on the left.
2. Walk to the desk at the far end and right-click the keyboard.
3. It says `READY.` Type `PRINT 6*7` and press Return.
4. `LOAD SNAKE`, then `RUN`. Steer with the arrows. Ctrl+C stops it.

`LOAD` alone names the other programs, `HELP` the words it knows. [BASIC](guide:computers/basic) explains them.

## A walk through it

**On the left, what makes it run**

| Cabinet | Does |
|---|---|
| POWER | 5 volts for everything, with a switch and a meter |
| CLOCK | the beat. The **knob** sets it from 3,500 to 20,000 a second; hold right-click on it and drag. The button starts the computer over |
| PROCESSOR | above, lamps for what is on the bus: 16 for the address, 8 for the byte. Below, the [processor](guide:parts/processor) |
| MEMORY | on one board 32 KB for your programs, on the other 24 KB that hold BASIC |

**On the right, how it meets the world**

| Cabinet | Does |
|---|---|
| FREE SLOTS | room for six [boards of your own](guide:computers/own_cards), for the [ports](guide:computers/running_a_factory) that run a factory, or for a [radio](guide:ready/radio65) |
| OUTPUTS | eight wires out. The first one lights the lamp beside it |
| INPUTS | eight wires in, each with a switch. The lever closes the eighth |
| TAPE | the recorder, for [keeping programs](guide:computers/tape). Put a tape on it: it is printed without one |

Try `OUT 1` and look at the lamp. Then throw the lever by the inputs and type `PRINT IN(8)`.

## Good to know

- At rest it costs the server very little: BASIC waits for a key with the processor asleep. Games and long sums take more, the more the higher the clock is set. If your game slows down, turn the knob back.
- It goes on where it was when the world is opened again.
- To run it on your own power, take the [creative source](item:voltaic:creative_dc_source) out. A **Regulator Card** in the Power Card's place wants 8 to 15 V and makes the 5 V itself: a [dynamo that turns slowly](guide:power/dynamo#feeding-the-field-yourself) gives them.

## Inside

Eleven boards, a screen, a keyboard and a bus between them. The processor alone is made of some 8,500 transistors, and it works through every one of its beats. Point at a chip in the **Circuit diagram** to see what each of its leads does.
