[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_timer.png" alt="Dual timer (VT556)" width="320" align="right">

**Two timers in one package.**

Each half is a complete [timer](Timer-VT555), with leads of its own but for the supply. They come in handy together: one sets a delay and the other a pulse, or a slow one switches a fast one on and off.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_timer-15.png" alt="The first timer's output works the second one's reset, so the red LED flickers in bursts.">

*The first timer's output works the second one's reset, so the red LED flickers in bursts.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

As two single ones. Tie the reset of a timer you use to VCC, unless something should be able to stop it, as here.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply for both, 3 to 18 V. |
| **GND** | Ground for both. |
| **1OUT** | First timer's output. Its other leads all start with 1. |
| **2OUT** | Second timer's output. Its other leads all start with 2. |
| **1/RST** | Low holds the first timer's output low. |
| **2/RST** | Low holds the second timer's output low. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-dual_timer-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 2 × Dual Timer (VT556) |
