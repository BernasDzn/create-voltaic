---
item: led_screen
block: led_screen[facing=south]
group: build
order: 3
summary: A screen of coloured LEDs for a bus. Put several together, and they make one.
tags: display, screen, monitor, led, matrix, sign, text, colour, computer, pixels
see: computers/pictures, computers/own_cards, create/displays
---
Each block has 16 by 16 characters of 8 by 8 pixels. Place them side by side, up to **six across and four down**, as a full rectangle: the frame goes round all of them and they are one screen. Any of its blocks may touch the bus, at the back or at an edge.

It listens at $8000. Only characters and colours go to it over the bus. The chip behind the glass makes the pixels of them and remembers them, so the computer has its hands free.

| Address | Write | Read |
|---|---|---|
| $8000 | a character. The cursor goes on by itself | the character at the cursor |
| $8001 | the column. Add 128, and the cursor stays where it is after writing | the column, plus 128 while it is busy |
| $8002 | the row | the row |
| $8003 | the colours: the letter's in the low four bits, the ground's in the high four | those of the character at the cursor |

13 begins a new line, 12 clears it all, 8 goes back one. At the end of the last row everything moves up.

- It shines, and brighter the more of its LEDs are lit.
- They take their current from the bus's 5 V. A large screen all in white wants a supply that can give it.
- From BASIC, use `PRINT`, `PUT` and `PLOT`: see [Pictures and games](guide:computers/pictures).
