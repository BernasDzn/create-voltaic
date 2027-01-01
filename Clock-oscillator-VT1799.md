[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-clock.png" alt="Clock oscillator (VT1799)" width="320" align="right">

**A steady square wave of any speed from kilohertz up. One resistor sets it.**

The frequency is 200,000,000 divided by the ohms at **SET**: 20 kΩ gives 10 kHz.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-clock-15.png" alt="Half a millisecond across. Twice the resistance, half the speed.">

*Half a millisecond across. Twice the resistance, half the speed.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

Put a [potentiometer](Potentiometer) in series with a fixed resistor for a knob. The [Voltaic-65](The-Voltaic-65-computer) has 10 kΩ and 47 kΩ, so its knob goes from 3,500 beats a second to 20,000.

> **Note:** Every beat of a clock is worked out, with all it sets off. A computer at 20 kHz takes about twice the work of one at 10.

For less than a kilohertz, use a [timer](Timer-VT555), or divide it with a [counter](12-stage-ripple-counter-VT14040).

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 5 V. |
| **GND** | Ground. |
| **SET** | A resistor from here to ground sets the speed. |
| **OUT** | The square wave. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-clock-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Clock Oscillator (VT1799) |

## See also

| | |
|---|---|
| **[Timer (VT555)](Timer-VT555)** | The timer chip: a resistor and a capacitor set how long, and it blinks, delays or pulses. |
| **[Quartz crystal](Quartz-crystal)** | A sliver of quartz that rings at one frequency and holds an oscillator to it. |
| **[12-stage ripple counter (VT14040)](12-stage-ripple-counter-VT14040)** | Divides a clock by two, twelve times over. |
