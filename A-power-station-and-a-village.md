[Things to build](Things-to-build) › Power

**One big engine, a 2400 V line, and as many villages as you like.**

**At the station**

1. A steam engine or large water wheels on an [Alternator](Alternator), geared to **128 RPM**: 2400 V, 50 Hz, up to 40 kW.
2. A [Circuit Breaker](Circuit-Breaker) right behind it.
3. An [Earth Stake](Earthing) on the − side, so that a fault in a machine far away trips something.

**On the way**

Medium cable on [Wire Connectors](Wire-Connector), every 24 blocks at most. At 2400 V light wire does too, up to 16 A.

**In the village**

4. A [Power Transformer](Power-Transformer): 2400 V in, 240 V out.
5. A breaker for each street.
6. [Induction Motors](Induction-Motor) and 240 V lamps straight onto it.
7. A [Mercury-Arc Rectifier](Mercury-Arc-Rectifier) for whatever wants DC, with a battery behind it to ride over a stop.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-power_station-27.png" alt="300 m of line lie between the two. Hardly a volt is lost on the way.">

*300 m of line lie between the two. Hardly a volt is lost on the way.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

A second alternator on the same line doubles the power, but the two must be [in step](Two-alternators-on-one-line) first.

## See also

| | |
|---|---|
| **[Alternator](Alternator)** | Makes 2400 V AC at 50 Hz, up to 40 kVA. 3 × 3 × 2 blocks. |
| **[Power Transformer](Power-Transformer)** | Trades 2400 V for 240 V and back. AC only. 2 × 2 × 2 blocks, 25 kVA. |
| **[Mercury-Arc Rectifier](Mercury-Arc-Rectifier)** | Turns 240 V AC into 120 V DC, up to 10 kW, one way only. |
| **[Why high voltage carries far](Why-high-voltage-carries-far)** | The same power at ten times the voltage loses a hundredth in the wire. |
