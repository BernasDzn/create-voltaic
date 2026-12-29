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
supply: 12
part: R 3,1 right 4.7k
part: E 6,2 down 3
trace: 1,1 3,1
trace: 4,1 6,1 6,2
trace: 6,3 6,4 1,4
pin: VCC 1,1
pin: GND 1,4
slider: R1.value 300..10k log = 4.7k | Resistor, Ω
read: E1.amps | LED current, A
goal: Give the LED 10 mA | E1.amps > 0.009 and E1.amps < 0.011
solve: R1.value=1000 wait=0.2
caption: The LED keeps about 2 V for itself. The resistor takes the other 10 V and sets the current.
```

## Draw it

1. Open a [Drafting Table](item:voltaic:drafting_table) and leave **Supply** at 12 V.
2. Pick **VCC** from the list and click a point on the left. Pick **GND** and click another. These become the posts you wire up later.
3. Place a **Resistor**. Its value is at the side: 1k.
4. Place an **LED**, its **A** lead towards the resistor. Turn a part with the R key before you place it.
5. Pick **Trace** and drag from pad to pad, as in the picture.
6. The table runs what you draw. The LED lights up on the screen, or a red note tells you what is missing.

## Make it

In **creative**, print it at the [Creative PCB Table](item:voltaic:creative_pcb_table). In **survival** it goes through the [fabrication line](guide:boards/fabrication): a photomask, copper, acid and a hot plate, most of it in machines you already have from Create.

## Lay it down

Place the card on the ground like a plate. Its posts are where you drew the pins. Give it 12 V: + to VCC, − to GND.

## Power for it

> [!WARNING]
> On your 120 V line this board lasts a blink, and it burns out for good. Small boards want a small supply.

The easiest is a [Thermopile](item:voltaic:thermopile) on a lit campfire: 12 V, with nothing that turns. Give it four minutes to warm up. Many boards of this guide run on 12 V as they are.

Logic chips mostly want **5 V**. The **5 V Supply** among the drafting table's saved layouts, group *Power*, makes them from the thermopile's 12 with a [regulator](guide:parts/regulator_5v). Wire the others to its **+5V** and ground. For more than a few watts, a [dynamo that turns slowly](guide:power/dynamo#feeding-the-field-yourself) makes 12 V from your water wheel.
