---
item: mimic_board
block: mimic_board[facing=south,left=true,right=true,top=true,bottom=true]
group: room
order: 3
summary: A wall that shows your network live. Touch a breaker on it, touch it again, and it works.
tags: wall panel, display, screen, monitor, diagram, single line, schematic, big screen, control room
see: power/control_cabinet, power/outstation, ready/control_room
---
Boards that make a **rectangle**, up to 14 across and 8 down, are one board. Any side of it has to touch a [Control Cabinet](item:voltaic:control_cabinet): no wire goes between the two. The more boards, the larger the drawing.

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
