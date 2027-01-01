[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp.png" alt="Dual op-amp (VT358)" width="320" align="right">

**Two amplifiers that multiply the difference of their inputs by a very large number.**

By itself it is a **comparator**: whichever input is higher decides whether the output slams up or down. Feed the output back to the − input and it becomes precise: it does whatever it takes to keep its two inputs equal.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp-19.png" alt="The output is the input times 1 + R1 / R2, until it runs out of supply.">

*The output is the input times 1 + R1 / R2, until it runs out of supply.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Get 3 V out from 0.5 V in

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp-19-b.png" alt="The same circuit, solved">

</details>

## Three circuits to know

| Circuit | Wire it |
|---|---|
| **Follower** | output straight to IN−, signal on IN+. The same voltage, now with some strength behind it. |
| **Amplifier** | as above: times 1 + R1 / R2. |
| **Comparator** | signal on one input, a [potentiometer](Potentiometer) on the other, no feedback. A resistor of about 100 times the source's from the output back to IN+ stops it chattering at the threshold. |

## Good to know

- Its inputs work down to ground, but its output only gets within about a volt and a half of the supply.
- It is quick up to about 1 MHz divided by the [gain](Glossary#gain).
- An output can give some 20 mA: an LED or a transistor, not a motor.

## What kills it

More than 32 V of supply, or half a watt.

## Leads

| Lead | What it is for |
|---|---|
| **1OUT** | First amplifier's output. |
| **1IN-** | Its inverting input. |
| **1IN+** | Its non-inverting input. |
| **GND** | Ground, or the negative supply. |
| **2IN+** | Second amplifier's non-inverting input. |
| **2IN-** | Its inverting input. |
| **2OUT** | Its output. |
| **VCC** | Supply, 3 to 32 V. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-opamp-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × Dual Op-Amp (VT358) |

## See also

| | |
|---|---|
| **[Op-amp (VT741)](Op-amp-VT741)** | The classic op-amp, for a split supply, with leads to trim its offset. |
| **[Quad op-amp (VT324)](Quad-op-amp-VT324)** | Four op-amps that run on one supply and work right down to ground. |
| **[Dual comparator (VT393)](Dual-comparator-VT393)** | Two comparators that answer one question: which input is higher? |
| **[Feedback](Feedback)** | Let a machine see what it does. The other way round, let it egg itself on. |
