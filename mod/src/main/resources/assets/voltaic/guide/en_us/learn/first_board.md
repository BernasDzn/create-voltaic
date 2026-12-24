---
title: Your first circuit board
group: boards
order: 1
icon: circuit_card
summary: An LED, a resistor and four traces. Draw it, make it, lay it down.
tags: pcb, led, draw, drafting, print, design
see: boards/drafting_table, boards/fabrication, parts/led
---
Boards are for everything too small for blocks: a light that blinks, a lock that opens to a code, a radio. They run on a few volts and a few thousandths of an amp.

```demo
supply: 5
part: R 3,1 right 1k
part: E 6,2 down 3
trace: 1,1 3,1
trace: 4,1 6,1 6,2
trace: 6,3 6,4 1,4
pin: VCC 1,1
pin: GND 1,4
slider: R1.value 100..10k log = 1k | Resistor, Ω
read: E1.amps | LED current, A
goal: Give the LED 10 mA | E1.amps > 0.009 and E1.amps < 0.011
solve: R1.value=280 wait=0.2
caption: The LED keeps about 2 V for itself. The resistor takes the other 3 V and sets the current.
```

## Draw it

1. Open a [Drafting Table](item:voltaic:drafting_table) and set **Supply** to 5 V.
2. Pick **VCC** from the list and click a point on the left. Pick **GND** and click another. These become the posts you wire up later.
3. Place a **Resistor**. Its value is at the side: 300.
4. Place an **LED**, its **A** lead towards the resistor. Turn a part with the R key before you place it.
5. Pick **Trace** and drag from pad to pad, as in the picture.
6. The table runs what you draw. The LED lights up on the screen, or a red note tells you what is missing.

## Make it

In **creative**, print it at the [Creative PCB Table](item:voltaic:creative_pcb_table). In **survival** it goes through the [fabrication line](guide:boards/fabrication): a photomask, copper, acid and a hot plate, most of it in machines you already have from Create.

## Lay it down

Place the card on the ground like a plate. Its posts are where you drew the pins. Give it 5 V: + to VCC, − to GND.

> [!WARNING]
> The supply you set in the drafting table is only for trying it out. On a real 120 V line this LED lasts a blink. Give small boards a small supply.
