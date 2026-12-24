---
item: solenoid_switch
block: solenoid_switch[face=wall,facing=south]
group: switch
order: 2
summary: Closed while it gets a redstone signal. Where redstone meets the wires.
tags: redstone, lever, button, remote
terminals:
  line: On top. The supply side.
  load: Below. Towards what it switches.
---
Give it redstone from any side: a lever, a detector, a Redstone Link. It makes no power of its own, so it goes in a circuit that has a supply.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: sol solenoid_switch[face=wall,facing=south] 2 1 0
block: lamp incandescent_lamp[facing=up,bulb=120v_60w] 4 0 0
wall:
wire: bat.+ sol.line light
wire: sol.load lamp.+ light
wire: lamp.- bat.- light
toggle: sol.powered | Redstone
read: lamp.amps | Current
caption: The redstone is the button here.
```

For heavy or high-voltage loads let it work the coil of a [Contactor](guide:wiring/relay) instead.
