---
part: COHERER
order: 10
summary: A glass tube of metal filings that starts conducting when a radio wave shakes it.
tags: detector, filings, tapper, decoherer, spark, marconi, branly
leads:
  1: The filings.
  2: The filings' other end.
  T+: The tapper's coil.
  T-: The tapper's other end.
see: parts/spark_gap, parts/relay, radio/receiving
---
The filings hardly touch, a megohm or so. A third of a volt of radio across them welds the points together, down to some 40 Ω, and there they stay. So it needs its **tapper**, a little hammer that knocks the tube and loosens them. Wire the hammer's coil [in series](term:series) with the filings and a battery, and it resets itself.

Its value is the tapper's voltage.

```demo
layout: radio/coherer_receiver
station: 610k 3 off
speed: 0.2
toggle: station | The far station sends
slider: VC1.set 0..1 = 0.25 | Tuning
read: CH1.amps | Through the filings, A
plot: CH1.amps | Through the filings, A
span: 0.6
caption: While the station sends, the hammer keeps knocking and the filings keep sticking again.
```

It only says "there is a wave", and doesn't care which. It suits sparks and Morse, not voices.
