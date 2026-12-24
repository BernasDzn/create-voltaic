---
item: creative_rf_generator
block: creative_rf_generator[face=floor,facing=south]
group: source
order: 6
summary: A carrier up to 200 kHz, plain, AM or FM, and keyed by redstone.
tags: radio, carrier, modulation, am, fm, morse, cw
see: principles/modulation, radio/index
terminals:
  +: The output, behind 50 Ω.
  -: The return.
---
Set the [carrier](term:carrier), then the modulation: **AM** with its frequency and depth, or **FM** with its frequency and deviation. Set Output to **Redstone key** and a signal switches the carrier on and off with soft edges, so a button sends Morse without clicks.

```rig
block: gen creative_rf_generator[face=floor,facing=south] 0 0 0 carrier=1000 amplitude=10 modulation=1 mod_frequency=50 depth=0.8
block: load creative_electronic_load[face=floor,facing=south] 2 0 0 mode=0 resistance=1000
wire: gen.+ load.+ light
wire: gen.- load.- light
tick: 0.00005
slider: gen.modulation 0..2 = 1 | Off, AM, FM
slider: gen.depth 0..1 = 0.8 | AM depth
slider: gen.mod_frequency 10..100 = 50 | Modulation, Hz
plot: load.v | Output, V
speed: 0.005
span: 0.04
caption: Slowed down two hundred times. The outline of an AM carrier is the sound it carries.
```

This is for wires. To send through the air, draw a [transmitter](guide:radio/transmitting) on a board.
