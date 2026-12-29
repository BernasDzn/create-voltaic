---
part: VARISTOR
order: 1
summary: Lets nothing through below its voltage, and swallows anything above.
tags: surge, clamp, mov, protection, spike, lightning
see: parts/tvs, parts/fuse
---
Put it across what you want to protect. At its rated voltage it goes from megohms to a few ohms, in either direction, and turns the spike into heat.

```curve
supply: 12
part: MV 3,0 down 33
part: R 1,0 right 10k
trace: 0,0 1,0
trace: 2,0 3,0 5,0
trace: 3,1 3,3 0,3
pin: IN 0,0
pin: GND 0,3
pin: OUT 5,0
x: IN1 0..100 | Line, V
y: OUT1 | Behind it, V
series: MV1.value = 18, 33, 56 | Rated %s
caption: Below the rating the output follows the line. Above it, the varistor takes the rest through the resistor.
```

Across the supply pins of a board on a line in the open it also takes what [lightning](guide:wiring/lightning) nearby leaves over. Four of them renew the discs of a [Surge Arrester](item:voltaic:surge_arrester).

## What kills it

A long overvoltage. It is made for spikes, and sheds only a quarter of a watt: past about four times that it **fails short**. So put a [fuse](guide:parts/fuse) in front of it, and a dead varistor blows the fuse instead of burning on.
