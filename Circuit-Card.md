[Circuit boards](Circuit-boards) › Using

**A finished card. Lay it on a floor, wall or ceiling and it runs.**

**Right-click** a surface with the card. It lies the way you drew it, with its top row on the far edge. The wrench turns one on a floor or ceiling; sneak-wrench picks it up as it was.

Each pin stands up as a post, capped red for VCC, black for GND, blue for IN and yellow for OUT. Hold a spool to see their names.

## Feeding it

| Pin | Wire it to |
|---|---|
| VCC | the supply's +, at the voltage it was designed for |
| GND | the supply's − |
| IN | anything that makes a voltage: a switch from +, another board's output, a sensor |
| OUT | a relay coil, a pilot light, a meter, another board's input |

- An input left open reads low.
- An output is as strong as the part that drives it. A transistor can pull in a relay; it can't run a motor.
- More than 1.5 times the supply on VCC, or on a signal pin with no resistor behind it, burns the board. So does more than 25 W of heat.

> **Note:** Boards and the network trade voltages once a game tick. Inside a board things happen in millionths of a second; from one board to the next takes a twentieth. Keep fast signals on one board.

## Working it

**Right-click a part on the board** with an empty hand: switches flip, buttons press, and a knob turns while you **hold and drag**. A comparator reads the first OUT pin against the supply, or the board's panel meter if it has one.

A dead part smokes, and the goggles name it. **Right-click it with a new one of its kind** to swap it.

## Making one

In creative, the **Creative PCB Table** is a drafting table with a Print button. In survival, build the [fabrication line](The-fabrication-line).

## See also

| | |
|---|---|
| **[Drafting Table](Drafting-Table)** | The drawing board, 16 × 16 points. The circuit runs live while you draw it. |
| **[Redstone](Redstone)** | Which blocks obey a signal, and which give one. |
| **[PROM programmer](PROM-programmer)** | Change a memory chip's program on a board that is already laid. |
