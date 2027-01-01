[Power](Power) › Storage

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-battery.png" alt="Lead-Acid Battery" width="320" align="right">

**Stores 4.8 kWh at 120 V. Keeps the lights on when the wind drops.**

Put one across your dynamo's output, and turn the dynamo's rheostat up to 132 V: at 120 V nothing would flow in. While the shaft turns, the battery fills; when it stops, the battery takes over without a flicker.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-battery-14.png" alt="Close the switch only when the dynamo's voltage is above the battery's, or the battery drives the dynamo as a motor.">

*Close the switch only when the dynamo's voltage is above the battery's, or the battery drives the dynamo as a motor.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Charge the battery

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-battery-14-b.png" alt="The same circuit, solved">

</details>

## A bank

Place batteries one behind the other with the same facing and [busbars](Glossary#busbar) strap them together [in parallel](Glossary#parallel). Wire to any one of them. Goggles on any battery show the whole bank.

Only batteries of the same kind strap together. A lead-acid and a nickel-iron one want different voltages.

## Charging it

- **132 V** fills it in a few hours and then holds it full. It can stay there for good: the current dies away by itself.
- **144 V** is quicker, but once the battery is nearly full the current splits water into gas. It bubbles, warms up and uses up its water. Do that now and then, not always.
- The last tenth goes in slowly at any voltage.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-battery-48.png" alt="What a rested battery takes at three voltages. The fuller it is, the less.">

*What a rested battery takes at three voltages. The fuller it is, the less.*

## A heavy load

The charge sits in the depth of the plates and has to soak to their surface. Draw 4 A and you get nearly all of the 40 Ah; draw 40 A and the voltage gives way when only half is out. The rest isn't lost: let the battery stand for a while and it comes back. Goggles show the charge *at the plates* when it differs from the whole.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-battery-65.png" alt="Terminal voltage at three loads, after a rest at each charge.">

*Terminal voltage at three loads, after a rest at each charge.*

## Looking after it

| What goes wrong | What to do |
|---|---|
| **Left flat**, below about a third, its plates grow hard sulphate and hold less, a few percent a day. | Charge it. A day or two at 144 V dissolves the sulphate again. |
| **Water** goes with the gas. Below a quarter the plates stand in air and die. | Right-click with a water bucket or bottle, or connect a pipe. A full one holds 2 buckets. |
| **Frost.** Flat, the acid is almost water and freezes at −8 °C. Full, it stands −60 °C. | Keep it charged in cold biomes. |
| **Heat** above 55 °C, from a short or hard use, sheds the plates. | A fuse, and more batteries in the bank. |
| **Plates worn out**, for whatever reason. | Right-click with 2 zinc ingots, or lead ones if you have them, for new plates. They start out empty. |

Goggles tell you when any of this happens. Sneak to see its water, temperature and what it still holds.

## What to know

- A new battery is half charged. Charge, water and wear stay with the item when you break it.
- To charge it from the sun, put a [Solar Charger](Solar-Charger) between it and the panels.
- For AC, put an [Inverter](Inverter) behind it.
- A comparator reads the charge, from 0 to 15.
- It pushes **700 amps** into a short. Put a [Fuse Box](Fuse-Box) or a [Circuit Breaker](Circuit-Breaker) right at its + terminal.
- Can't look after it? The [Nickel-Iron Battery](Nickel-Iron-Battery) forgives everything.

## Terminals

| Terminal | What it is for |
|---|---|
| **+** | Red cap. Charges when the circuit holds it above the battery's own voltage, feeds the circuit when it is below. |
| **−** | Blue cap. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/power-battery-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Oak Planks, Copper Ingot, 2 × Iron Sheet, Glass, Zinc Ingot | Lead-Acid Battery |

## Used to make

[Control Cabinet](Control-Cabinet)

## See also

| | |
|---|---|
| **[Inverter](Inverter)** | Turns DC into 240 V AC, 10 kVA, and charges the battery back from the AC when you ask it to. |
| **[Solar Charger](Solar-Charger)** | Takes the most out of solar panels at any hour, and charges a battery without ever overcharging it. |
| **[Nickel-Iron Battery](Nickel-Iron-Battery)** | Edison's battery. Nothing you do to it ruins it, but it wants 144 V. |
| **[Dynamo](Dynamo)** | A small DC generator. Gives 120 V at 128 RPM and up to 20 A. |
| **[Mercury-Arc Rectifier](Mercury-Arc-Rectifier)** | Turns 240 V AC into 120 V DC, up to 10 kW, one way only. |
