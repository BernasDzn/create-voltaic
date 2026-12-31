---
title: Computers
summary: A home computer with a screen and a keyboard, programmed in BASIC. It plays games, and it can run your factory.
icon: keyboard
order: 85
groups:
  use: Using one
  build: Building one
---
The mod has a whole computer of the kind that stood in living rooms in 1983: an 8-bit processor, 32 kilobytes of memory, a colour screen, a keyboard, and [BASIC](guide:computers/basic) from the moment it is switched on. It isn't a block that pretends. Its chips are made of transistors like all the others, and the processor runs real 65C02 code.

```view
block: led_screen[facing=south,left=true,right=true,top=true,bottom=true], keyboard[facing=south], backplane
```

## To begin

1. Print the [Voltaic-65](guide:ready/voltaic65), a small hall with the computer in it. Throw the knife switch by the door.
2. Right-click the keyboard at the far end and type `PRINT 6*7`, then Return.
3. `LOAD SNAKE`, then `RUN`.

For the same computer at work, print the [Voltaic Works](guide:ready/factory): it runs a whole factory from the moment it is there.

## What it is good for

| You want | Read |
|---|---|
| to write a program | [BASIC](guide:computers/basic) |
| a game, or a sign that moves | [Pictures and games](guide:computers/pictures) |
| a factory that keeps its own stock, with a screen that shows it | [A factory that runs itself](guide:computers/running_a_factory) |
| a few machines that switch on by a plan | [A factory on wires](guide:computers/factory) |
| two computers that talk to each other, or one far away that you give orders | [Computers by radio](guide:computers/radio) |
| several computers side by side that share their readings and their programs | [Computers on a cable](guide:computers/network) |
| to keep a program, or give it to somebody | [Programs on tape](guide:computers/tape) |
| a computer of your own shape | [Building your own](guide:computers/own_cards) |

For a small job, take a [Microcontroller](guide:parts/microcontroller): one chip on a board of your own, [programmed](guide:computers/chip_language) in much the same language, that costs you and the server next to nothing.
