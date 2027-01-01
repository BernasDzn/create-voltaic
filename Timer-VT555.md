[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-timer.png" alt="Timer (VT555)" width="320" align="right">

**The timer chip: a resistor and a capacitor set how long, and it blinks, delays or pulses.**

Inside are two comparators and a latch. When **TRIG** falls below a third of the supply, OUT goes high and the discharge switch lets go. When **THR** climbs past two thirds, OUT goes low and DIS pulls the capacitor down. Everything it does follows from that.

## Blinking

Join TRIG and THR to the capacitor, and it swings between a third and two thirds for ever.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-timer-21.png" alt="The capacitor climbs through both resistors and falls through R2 alone.">

*The capacitor climbs through both resistors and falls through R2 alone.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make it blink ten times a second

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-timer-21-b.png" alt="The same circuit, solved">

</details>

- High for 0.69 × (R1 + R2) × C
- Low for 0.69 × R2 × C

## One pulse

For a single pulse of 1.1 × R × C, join DIS and THR to the capacitor, charge it through one resistor R, and hold TRIG high through 10 kΩ. A [button](Button) from TRIG to ground starts it, and it finishes on time however short the press.

## Good to know

This is the CMOS kind: it draws next to nothing, runs from 3 V, and its output reaches both rails. The [4060](14-stage-counter-and-oscillator-VT14060) does longer times with a smaller capacitor.

## What kills it

More than 18 V, or VCC and GND the wrong way round.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 18 V. |
| **GND** | Ground. |
| **TRIG** | Below a third of VCC it turns OUT on. |
| **THR** | Above two thirds of VCC it turns OUT off. |
| **DIS** | Pulled to ground while OUT is low, to empty the capacitor. |
| **OUT** | The output. Good for 100 mA either way. |
| **/RST** | Low forces OUT low. Tie it to VCC when you don't need it. |
| **CTRL** | The two-thirds point itself. 10 nF to ground keeps it quiet, or push it to change the timing. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-timer-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Timer (VT555) |
