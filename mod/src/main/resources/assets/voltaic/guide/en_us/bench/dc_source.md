---
item: creative_dc_source
block: creative_dc_source[face=floor,facing=south]
group: source
order: 1
summary: Any steady voltage from −100 to 100 kV, behind a resistance you choose.
tags: supply, battery, infinite, bench
terminals:
  +: The output. Negative if you ask for a negative voltage.
  -: The return.
---
An infinite battery. Its internal resistance starts at 10 mΩ, so a short circuit draws thousands of amps and burns your wire, as on any stiff supply. Raise it to 1 Ω and the same short from 24 V draws 24 A.

```rig
block: src creative_dc_source[face=floor,facing=south] 0 0 0 voltage=24 resistance=1
block: load creative_electronic_load[face=floor,facing=south] 2 0 0 mode=0 resistance=20
wire: src.+ load.+
wire: src.- load.-
slider: src.voltage -120..120 = 24 | Voltage, V
slider: src.resistance 0.01..100 log = 1 | Internal resistance, Ω
slider: load.resistance 0.1..100 log = 20 | Load, Ω
read: load.volts | At the load
read: load.amps | Current
read: load.watts | Power
caption: The load gets the most power when its resistance equals the source's.
```
