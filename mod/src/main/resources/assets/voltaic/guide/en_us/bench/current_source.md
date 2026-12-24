---
item: creative_current_source
block: creative_current_source[face=floor,facing=south]
group: source
order: 5
summary: Pushes the same current through whatever you connect, up to a voltage limit.
tags: constant current, compliance, supply
terminals:
  +: The current comes out here.
  -: And goes back in here.
---
A voltage source holds the volts and lets the amps go where they like. This does the opposite. If the load would need more than the **compliance voltage** (1 kV to begin with), it holds that instead and says it is limiting. With nothing connected, that is where it sits.

```rig
block: src creative_current_source[face=floor,facing=south] 0 0 0 current=2 compliance=100
block: r resistor_bank[facing=south] 2 0 0 ohms=10
wire: src.+ r.line
wire: r.load src.-
slider: src.current 0..10 = 2 | Current, A
slider: r.ohms 1..200 log = 10 | Resistor, Ω
read: r.volts | Voltage needed
read: r.amps | Current
caption: Raise the resistance until it needs more than 100 V, and the current gives way.
```
