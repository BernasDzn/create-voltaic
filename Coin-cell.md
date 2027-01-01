[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-coin_cell.png" alt="Coin cell" width="320" align="right">

**A 3 V battery on the board, good for a few milliamps for a few days.**

Three volts without a wire to the grid. It holds 225 mAh and no more: at 1 mA that is 225 hours, at 10 mA about 22.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-coin_cell-11.png" alt="The board has no supply pin at all. The cell does the work.">

*The board has no supply pin at all. The cell does the work.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

It is a source like any other: + to what you feed, - to the board's ground. It keeps a small circuit going when the supply fails, through a [Schottky diode](Schottky-diode) so that the supply doesn't try to charge it.

## Good to know

- Its own 12 Ω limits it to about 0.25 A into a short, and less as it empties.
- The voltage hardly moves until the last tenth of its charge, then sags quickly. Goggles show what is left.
- It is not rechargeable. When it is flat, right-click it with a fresh one in hand.

## Leads

| Lead | What it is for |
|---|---|
| **+** | Plus, 3 V. |
| **-** | Minus. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-coin_cell-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Zinc Nugget, Iron Sheet, Paper | 2 × Coin Cell |
