[Computers](Computers) › Building one

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-led_screen.png" alt="LED Screen" width="320" align="right">

**A screen of coloured LEDs for a bus. Put several together, and they make one.**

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
- From BASIC, use `PRINT`, `PUT` and `PLOT`: see [Pictures and games](Pictures-and-games).

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-led_screen-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 5 × RGB LED, Redstone Dust, 2 × [Bus Duct](Backplane-and-Bus-Duct), Brass Casing | 2 × LED Screen |

## See also

| | |
|---|---|
| **[Pictures and games](Pictures-and-games)** | Colours, characters, points and keys. All that Snake is made of. |
| **[Building your own](Building-your-own)** | What a computer needs at the least, where everything is, and how to add a board of your own. |
| **[Display Links](Display-Links)** | Put any voltage, current, power or charge up on a display board. |
