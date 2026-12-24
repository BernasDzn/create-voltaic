---
part: PHOTOCELL
order: 2
summary: Its resistance falls in the light. Tells day from night.
tags: ldr, light, sensor, daylight, cadmium
see: parts/photodiode, parts/phototransistor, builds/sensor_boards
---
Its value is its resistance at 10 lux, a dim room. In full dark it is a couple of hundred times that; in daylight, almost nothing. It sees the sky, the weather, and lamps at the board's own block.

```demo
supply: 5
part: R 3,0 down 10k
part: LD 3,3 down 20k
trace: 0,0 3,0
trace: 3,1 3,3
trace: 3,4 3,6 0,6
trace: 3,2 5,2
pin: VCC 0,0
pin: GND 0,6
pin: OUT 5,2
slider: light 0.1..10k log = 300 | Light, lux
read: OUT1 | Output, V
plot: OUT1 | Output, V
span: 8
goal: Get the output above 4 V | OUT1 > 4
solve: light=0.2 wait=10
caption: High in the dark. It answers light in hundredths of a second, and dark in seconds.
```

| Light | Lux |
|---|---|
| full moon | 0.3 |
| a dim room | 10 |
| a well lit room | 300 |
| overcast day | 10 000 |
| full sun | 100 000 |

It sheds a tenth of a watt, so don't put it straight across a high supply. For something quick, use a [Photodiode](guide:parts/photodiode).
