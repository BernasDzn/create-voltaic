---
item: resistor_bank
block: resistor_bank[facing=south]
group: switch
order: 4
summary: A cast-iron resistor for limiting current and slowing motors. Gets hot.
tags: rheostat, dimmer, load, ohms, starter
terminals:
  line: One stud on top.
  load: The other. Either way round.
  earth: The iron frame.
---
It goes [in series](term:series): what it holds back it turns into heat, and it glows when that is a lot.

- **Sneak-right-click with an empty hand** to set 0.5, 1, 2, 5, 10, 20, 50 or 100 Ω.
- **Redstone** shorts out sections: the stronger the signal, the lower the resistance, down to almost nothing at 15.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=90
block: r resistor_bank[facing=south] 2 0 0 ohms=20
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 4 0 0
wire: bat.+ r.line light
wire: r.load lamp.+ light
wire: lamp.- bat.- light
slider: r.ohms 0.5..500 log = 20 | Resistor bank, Ω
read: lamp.volts | Lamp
read: r.watts | Wasted as heat
read: r.temperature | Bank temperature
goal: Dim the lamp to under 60 V | lamp.volts < 60
solve: r.ohms=500 wait=2
caption: As a dimmer it works, and wastes what it takes.
```

> [!NOTE]
> It is not a load by itself: across a supply it draws whatever its ohms allow. For a dummy load use [Electric Heaters](item:voltaic:electric_heater). For smooth speed control without the waste, use a [Ward Leonard drive](guide:builds/ward_leonard).
