[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-ripple_counter.png" alt="12-stage ripple counter (VT14040)" width="320" align="right">

**Divides a clock by two, twelve times over.**

Twelve halvings in a row. A [clock](Glossary#clock) of 16 Hz comes out of Q1 at 8 Hz, of Q5 at one flash every two seconds, and of Q12 once in four minutes.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-ripple_counter-15.png" alt="Q8 on the left, Q1 on the right. Read as a number, they count to 255.">

*Q8 on the left, Q1 on the right. Read as a number, they count to 255.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

- **A long delay** from a quick, accurate clock: pick the output that takes as long as you need.
- **A clock for something slow** from one that is fast.

## Good to know

Each stage waits for the one before, so for an instant after each clock the number is not yet right. That is fine for lamps and delays. To compare or decode the count, use the [synchronous one](4-bit-counter-VT4161).

Its outputs are out of order round the chip, and Q1 is by itself in the corner.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **CLK** | Counts as it falls. |
| **RST** | High sets everything to 0. Tie it to ground. |
| **Q1** | Half the clock's frequency. Each next one is half the one before, down to Q12. |
| **Q12** | The clock divided by 4096. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-ripple_counter-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × 12-Stage Ripple Counter (VT14040) |
