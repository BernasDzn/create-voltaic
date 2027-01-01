[Power](Power) › Changing it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-inverter.png" alt="Inverter" width="320" align="right">

**Turns DC into 240 V AC, 10 kVA, and charges the battery back from the AC when you ask it to.**

The way from a battery to everything that wants AC: transformers, long lines, induction motors. Inside, transistors switch the DC on and off thousands of times a second, for a little longer or a little shorter each time, and the coil on the roof smooths that into a sine wave.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-inverter-18.png" alt="The motor's starting current would trip a small breaker. The inverter holds it at two and a half times its rating.">

*The motor's starting current would trip a small breaker. The inverter holds it at two and a half times its rating.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Run the motor from the battery

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-inverter-18-b.png" alt="The same circuit, solved">

</details>

## It shares the work

Wire several inverters, or an inverter and an [Alternator](Alternator), to the same line. An inverter first watches the line and gets in step with it, which takes a second or two, and only then joins. No synchroscope needed.

From then on they share the load by themselves. Each lets its frequency sink a little as its load grows, 4 % at full load, and so does the governor of an alternator. Whoever does too little is ahead of the others and takes over more. That is why a loaded line stands at 48 or 49 Hz and not at 50.

## It charges, too

The **right knob** sets the frequency it would have without a load. Hold right-click on it and drag.

- **At the line's frequency or above** it gives power.
- **Below it**, it takes power out of the line and charges the battery. Three or four hertz are enough for as much as the battery takes.

The **left knob** sets the volts it stops charging at, for every 120 V battery in series: 132 V holds a lead-acid battery full for good, 144 V suits a [nickel-iron one](Nickel-Iron-Battery).

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-inverter-58.png" alt="Turn the knob below and above the line's 50 Hz and watch the battery fill and empty.">

*Turn the knob below and above the line's 50 Hz and watch the battery fill and empty.*

- [ ] **Try:** Charge the battery from the line

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-inverter-58-b.png" alt="The same circuit, solved">

</details>

So a battery room with an inverter takes over by itself when the water wheel stops, and one Redstone Link or a hand on the knob turns it back into a charger.

## When it stops

A **redstone signal** switches it off. It also switches itself off, with a red lamp, and tries again after a few seconds:

| Window | What happened | What to do |
|---|---|---|
| `OL` | A short, or far too much load for a second. | Look for the short. |
| `HOT` | More than its rating for a long time. | Less load, or a second inverter beside it. |
| `LO` | The battery or the wires couldn't keep up. | More batteries, thicker wires. |
| `HI` | More than 2500 V on the DC side. | Fewer volts. |

Full load draws about 85 amps from a single 120 V battery: that wants [heavy wire](Wires), and it empties the battery in half an hour. Two batteries in series need only half the current.

A comparator reads its load: 15 is full.

Unlike the [Rectifier](Mercury-Arc-Rectifier), which passes the AC's peaks on just as they come, it makes the DC side's volts itself, so it charges the battery from a weak line as well as from a strong one.

## Terminals

| Terminal | What it is for |
|---|---|
| **DC +** | DC in, 100 to 2500 V. On the reader's left, red. |
| **DC −** | DC in, the return. |
| **AC 1** | AC out, 240 V. On the reader's right. |
| **AC 2** | AC out, the other side. |
| **Earth (frame)** | The steel cabinet. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-inverter-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × IGBT, Electrolytic Capacitor, 2 × Copper Sheet, Inductor, Iron Sheet | Inverter |

## See also

| | |
|---|---|
| **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
| **[Solar Charger](Solar-Charger)** | Takes the most out of solar panels at any hour, and charges a battery without ever overcharging it. |
| **[Alternator](Alternator)** | Makes 2400 V AC at 50 Hz, up to 40 kVA. 3 × 3 × 2 blocks. |
| **[Mercury-Arc Rectifier](Mercury-Arc-Rectifier)** | Turns 240 V AC into 120 V DC, up to 10 kW, one way only. |
| **[Motor Drive](Motor-Drive)** | Runs a three-phase motor at any speed, forward and backward, from DC. Brakes it back into the battery. |
