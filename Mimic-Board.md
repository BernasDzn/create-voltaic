[Power](Power) › Control room

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-mimic_board.png" alt="Mimic Board" width="320" align="right">

**A wall that shows your network live. Touch a breaker on it, touch it again, and it works.**

Boards that make a **rectangle**, up to 14 across and 8 down, are one board. Any side of it has to touch a [Control Cabinet](Control-Cabinet): no wire goes between the two. The more boards, the larger the drawing.

## Reading it

| You see | It means |
|---|---|
| a thick line | a bus: everything on it is joined |
| bright pieces running | current, the way the power goes |
| a bar along the line | a breaker or switch, closed |
| a bar across it | open |
| **Given up** | the control room opened it, and closes it again when there is power |
| amber numbers | a machine close to all it can carry |
| red numbers, a red ring | too much, or an alarm nobody has seen yet |
| a line gone dark | dead |

The bottom row has the last thing that happened.

## Working it

- **A breaker:** right-click it and a frame appears. Right-click it **again** within five seconds, and it opens or closes. One touch alone never switches anything.
- **A generator, a regulator, a drive:** **hold right-click and drag**, and its knob turns, as if you stood beside it.

Everything else, such as names and who gives up first, is in the cabinet's window.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-mimic_board-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 3 × LED, 2 × Brass Sheet, Andesite Casing, 3 × [Light Copper Wire](Wires) | 4 × Mimic Board |

## See also

| | |
|---|---|
| **[Control Cabinet](Control-Cabinet)** | The head of a control room. It draws your whole network live, works every breaker in it, shares the load and finds faults. |
| **[Outstation](Outstation)** | The control room's eye and hand at one machine. Reads it, switches it, turns its knob. |
| **[Grid control room](Grid-control-room)** | Two dynamos, a battery and three streets, run from a chair before a wall that shows all of it. |
