[Power](Power) › Changing it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-solar_charger.png" alt="Solar Charger" width="320" align="right">

**Takes the most out of solar panels at any hour, and charges a battery without ever overcharging it.**

Panels give the most at one voltage, and that moves with the light, the heat and every shadow. A battery wants another one. The charger stands between them: it holds the panels at *their* best voltage and gives the same watts out at the *battery's*.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-solar_charger-18.png" alt="It tries a little more and a little less voltage five times a second, and keeps what gives more.">

*It tries a little more and a little less voltage five times a second, and keeps what gives more.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Take 900 W from six panels

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-solar_charger-18-b.png" alt="The same circuit, solved">

</details>

Now and then its window shows `----` for two seconds. It is going through the whole range then, since a row that is partly in the shade can have a second, better voltage far below the first.

## Setting it

Hold right-click on it and drag to set the volts it **stops at**, for every 120 V battery in series. It counts the batteries itself.

- **132 V** keeps a lead-acid battery full for good.
- **144 V** fills it faster and stirs its acid. Once the battery takes next to nothing any more, the charger goes back to 132 V by itself.
- For a [nickel-iron battery](Nickel-Iron-Battery) leave it at 144 to 150 V.

When the battery is full, the panels are let up and give only what is used. Nothing burns off.

## What fits

- **25 to 600 V** from the panels: one row of two to ten. Rows side by side add up their amps, all with equally many panels.
- **45 A** to the battery, 5.4 kW at 120 V. That is 27 panels. For more, put a second charger on the same battery.
- It loses 3 % of what goes through.

| Window | What it means |
|---|---|
| `740` | Watts into the battery. |
| `FULL` | The battery is at its volts. |
| `HI` | More than 600 V from the panels: make the rows shorter. |
| `OFF` | A redstone signal switches it off. |
| dark | No light on the panels. |

A comparator reads the current into the battery: 15 is 45 A.

> **Note:** Lamps and motors go on the **battery**, not on the charger alone. Without a battery there is nothing to hold them when a cloud comes.

## Terminals

| Terminal | What it is for |
|---|---|
| **Panels +** | The panels' +, 25 to 600 V. On the reader's left. |
| **Panels −** | The panels' −. |
| **Battery +** | The battery's +. On the reader's right. |
| **Battery −** | The battery's −. |
| **Earth (frame)** | The cabinet. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-solar_charger-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × N-Channel MOSFET, Electrolytic Capacitor, 4 × Brass Sheet, Inductor, Schottky Diode | Solar Charger |

## See also

| | |
|---|---|
| **[Solar Panel](Solar-Panel)** | 200 watts from a clear sky at noon. Put them side by side and they join into a row. |
| **[Lead-Acid Battery](Lead-Acid-Battery)** | Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops. |
| **[Inverter](Inverter)** | Turns DC into 240 V AC, 10 kVA, and charges the battery back from the AC when you ask it to. |
