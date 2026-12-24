---
item: ammeter
block: ammeter[face=wall,facing=south]
group: panel
order: 1
summary: Shows the current in one wire. Goes in series.
tags: meter, needle, current, shunt
see: instruments/voltmeter
terminals:
  line: One side. The current goes in here.
  load: The other side. Swap them if the needle goes backwards.
---
Cut one wire and put it in between. It has next to no resistance, so it changes nothing.

**Hold right-click on it and drag** for the range: 30, 150 or 300 A full scale. A comparator reads the needle.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: am ammeter[face=wall,facing=south] 1 1 0
block: vm voltmeter[face=wall,facing=south] 3 1 0
block: load creative_electronic_load[face=floor,facing=south] 3 0 0 mode=0 resistance=12
wall:
wire: bat.+ am.line
wire: am.load load.+
wire: load.- bat.-
wire: load.+ vm.+ light
wire: load.- vm.- light
slider: load.resistance 5..100 log = 12 | Load, Ω
read: am.reading | Ammeter, A
read: vm.reading | Voltmeter, V
caption: The ammeter sits in the wire. The voltmeter sits across the load.
```

> [!DANGER]
> Never wire an ammeter across a supply, from + to −. It is a piece of thick copper, and you have made a short circuit.
