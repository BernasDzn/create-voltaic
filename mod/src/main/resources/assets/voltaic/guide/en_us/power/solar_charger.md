---
item: solar_charger
block: solar_charger[facing=south,lamp=on]
group: convert
order: 4
summary: Takes the most out of solar panels at any hour, and charges a battery without ever overcharging it.
tags: mppt, maximum power point, solar, battery, charge controller, float, regulator, dc converter
see: power/solar_panel, power/battery, power/inverter
terminals:
  panel+: The panels' +, 25 to 600 V. On the reader's left.
  panel-: The panels' −.
  battery+: The battery's +. On the reader's right.
  battery-: The battery's −.
  earth: The cabinet.
---
Panels give the most at one voltage, and that moves with the light, the heat and every shadow. A battery wants another one. The charger stands between them: it holds the panels at *their* best voltage and gives the same watts out at the *battery's*.

```rig
block: a solar_panel[facing=south,plus=true] 0 0 0
block: b solar_panel[facing=south,plus=true,minus=true] 1 0 0
block: c solar_panel[facing=south,plus=true,minus=true] 2 0 0
block: d solar_panel[facing=south,plus=true,minus=true] 3 0 0
block: e solar_panel[facing=south,plus=true,minus=true] 4 0 0
block: f solar_panel[facing=south,minus=true] 5 0 0
block: ch solar_charger[facing=south] 7 0 0
block: bat lead_acid_battery[facing=south] 9 0 0 charge=50
wire: f.+ ch.panel+ medium
wire: a.- ch.panel- medium
wire: ch.battery+ bat.+ medium
wire: ch.battery- bat.- medium
slider: a.hour 5..19 = 8 | Time of day, h
slider: b.shade 0..100 = 0 | Shade on one, %
slider: ch.charge 126..150 = 132 | Charges up to, V
read: a.could + b.could + c.could + d.could + e.could + f.could | Panels could, W
read: ch.watts | Panels give, W
read: ch.volts | Panels, V
read: ch.out.amps | Into the battery, A
plot: ch.watts 0..1200 | Panels give, W
warm: 5
span: 12
goal: Take 900 W from six panels | ch.watts > 900
solve: a.hour=12 wait=8
caption: It tries a little more and a little less voltage five times a second, and keeps what gives more.
```

Now and then its window shows `----` for two seconds. It is going through the whole range then, since a row that is partly in the shade can have a second, better voltage far below the first.

## Setting it

Hold right-click on it and drag to set the volts it **stops at**, for every 120 V battery in series. It counts the batteries itself.

- **132 V** keeps a lead-acid battery full for good.
- **144 V** fills it faster and stirs its acid. Once the battery takes next to nothing any more, the charger goes back to 132 V by itself.
- For a [nickel-iron battery](guide:power/nickel_iron_battery) leave it at 144 to 150 V.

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

> [!NOTE]
> Lamps and motors go on the **battery**, not on the charger alone. Without a battery there is nothing to hold them when a cloud comes.
