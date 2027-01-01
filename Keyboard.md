[Computers](Computers) › Building one

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-keyboard.png" alt="Keyboard" width="320" align="right">

**Right-click it and type. It belongs on a bus, with a screen.**

Put it on a [backplane or a bus duct](Backplane-and-Bus-Duct): from below, from behind or from the side. Right-click, and what you type goes to the computer, while its screen fills your window.

| Key | Does |
|---|---|
| letters, Return, arrows | as they say |
| **Ctrl+V** | types in the text you have copied, line for line |
| **Ctrl+C**, or STOP | stops the program |
| the eye | has the window step aside, so that you see the screen in the room |
| Esc | gets up from it |

A long text that is pasted goes in as fast as the computer takes it, and it goes on when you have left.

## On the bus

It listens at $8100.

| Address | Read |
|---|---|
| $8100, $8102 | the time in sixteenths of a second, high byte and low |
| $8101 | the last key, plus 128 if it is new |
| $8103 | the keys that are down: 1 up, 2 down, 4 left, 8 right, 16 space, 32 Return, 64 Shift |

Write 1 to $8103 and it pulls **/IRQ** low when a key comes, 2 and it does every sixteenth of a second. A processor that waits for that with `WAI` costs next to nothing. STOP pulls **/NMI** low.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/computers-keyboard-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 6 × Push Button, 2 × Dark Oak Slab, [Bus Duct](Backplane-and-Bus-Duct) | Keyboard |

## See also

| | |
|---|---|
| **[BASIC](BASIC)** | The language of the Voltaic-65: every word it knows, and what it says when something is wrong. |
| **[LED Screen](LED-Screen)** | A screen of coloured LEDs for a bus. Put several together, and they make one. |
