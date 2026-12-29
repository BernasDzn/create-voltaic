---
title: Light up a board
group: think
order: 10
icon: circuit_card
summary: Draw it, make it, lay it down, light it.
tags: challenge, board, pcb, led, drafting, supply
see: learn/first_board, boards/drafting_table, boards/fabrication, parts/led
---
Everything small goes on circuit boards, and every one begins the same way: a **VCC** pin, a **GND** pin, and something that shows it is alive.

```challenge
id: board
```

- Draw it at the [Drafting Table](item:voltaic:drafting_table). It runs there already, so you know that it works before you make it.
- An LED always needs a resistor in its way. At 12 V, 1 kΩ gives it 10 mA.
- An LED passes current one way only. Its **A** lead goes towards +.
- 12 V comes from a [Thermopile](item:voltaic:thermopile) on a campfire. It takes four minutes to warm up.

> [!WARNING]
> 120 V straight from a dynamo burns a small board out for good.

## ? Show me one that works

```demo
supply: 12
part: R 3,1 right 1k
part: E 6,2 down 3
trace: 1,1 3,1
trace: 4,1 6,1 6,2
trace: 6,3 6,4 1,4
pin: VCC 1,1
pin: GND 1,4
read: E1.amps | LED current, A
caption: One resistor, one LED, four traces.
```
