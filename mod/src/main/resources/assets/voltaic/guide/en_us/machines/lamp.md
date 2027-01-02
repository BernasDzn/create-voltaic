---
item: incandescent_lamp
items: lamp_bulb_12v_10w, lamp_bulb_120v_60w, lamp_bulb_120v_100w, lamp_bulb_240v_60w, lamp_bulb_240v_100w, burnt_out_bulb
block: incandescent_lamp[facing=up,bulb=120v_60w]
group: light
order: 1
summary: A socket and five bulbs. A real filament that glows, dims and wears out.
tags: light, bulb, filament, socket, lumen, tungsten
see: machines/led_pilot_light, power/voltage_regulator
terminals:
  +: Red post. A filament works either way round, and on AC.
  -: Blue post.
---
The socket comes empty. **Right-click it with a bulb** to screw it in, with an empty hand to take it out. It goes on a floor, a wall or a ceiling, and a **wrench** turns its posts round the bulb.

| Bulb | Light | For |
|---|---|---|
| [12 V 10 W](item:voltaic:lamp_bulb_12v_10w) | 120 lm, level 5 | low-voltage circuits; ten in series on 120 V |
| [120 V 60 W](item:voltaic:lamp_bulb_120v_60w) | 860 lm, level 14 | ordinary lighting |
| [120 V 100 W](item:voltaic:lamp_bulb_120v_100w) | 1690 lm, level 15 | brighter, and still full light on a line that sags |
| [240 V 60 W](item:voltaic:lamp_bulb_240v_60w) | 710 lm, level 13 | 240 V mains and the station dynamo's bus |
| [240 V 100 W](item:voltaic:lamp_bulb_240v_100w) | 1340 lm, level 15 | brighter lighting on 240 V |

```rig
block: src creative_dc_source[face=floor,facing=south] 0 0 0 voltage=60 resistance=0.1
block: lamp incandescent_lamp[facing=up,bulb=120v_60w] 2 0 0
wire: src.+ lamp.+ light
wire: lamp.- src.- light
slider: src.voltage 0..300 = 60 | Supply, V
read: lamp.amps | Current
read: lamp.filament | Filament
read: lamp.light | Light level
read: lamp.wear | Life used, %
plot: lamp.amps | Current, A
span: 6
goal: Burn it out | lamp.burnt > 0
solve: src.voltage=300 wait=8
caption: Raise the voltage in one go and watch the current jump, then settle as the filament heats.
```

## Cold and hot

A cold filament has a fourteenth of its hot resistance, so a lamp draws a surge when you switch it on, and it fades out when you switch it off. Its light follows its temperature: on low voltage it glows a dim orange.

## Life

A bulb lasts 1000 in-game hours at its rated voltage, about 14 hours of play. Life falls with the **thirteenth power** of the voltage, as real bulbs' does:

| Voltage | Life |
|---|---|
| 10 % under | nearly four times as long, 30 % less light |
| rated | 1000 h |
| 10 % over | 300 h |
| 20 % over | 100 h |
| double | seconds |

A bulb you take out keeps its wear. A [Burnt-out Bulb](item:voltaic:burnt_out_bulb) goes back into copper and iron nuggets in the crushing wheels.
