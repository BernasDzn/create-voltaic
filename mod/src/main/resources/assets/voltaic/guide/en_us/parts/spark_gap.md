---
part: SPARK_GAP
order: 9
summary: Two brass balls. Nothing, nothing, nothing, then a spark.
tags: spark, arc, transmitter, oscillator, overvoltage, hertz
see: parts/coherer, parts/neon, radio/transmitting
---
Its value is the voltage it strikes at. Struck, it is nearly a short circuit until the current dies away, and then it is open again.

With a capacitor and a coil, each spark sets the pair ringing like a bell. That is how the first radios sent.

```demo
layout: radio/spark_transmitter
speed: 0.01
span: 0.03
toggle: KY1 | Hold the key
plot: SG1.volts | Across the gap, V
caption: Slowed down a hundred times. Hold the key: the capacitor charges, the gap strikes, and so on, some 200 times a second.
```

> [!NOTE]
> Every spark is worked out for real, and that is a lot of work. Keep a station to a few hundred sparks a second.
