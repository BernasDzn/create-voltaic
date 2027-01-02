---
item: wire_connector
block: wire_connector[facing=up]
group: wire
order: 3
summary: A porcelain insulator to carry lines along walls and poles, branch them, or go past 24 blocks.
tags: insulator, pole, junction, branch
terminals:
  +: One groove. Every wire on it is joined.
  -: The other groove, apart from the first, so one insulator carries a whole pair.
---
Put it on any solid face; it stands out from it, and falls off if the block behind goes. A **wrench** turns its two grooves a quarter, so that they lie across the line.

For a long line, plant poles up to 24 blocks apart and run + to + and − to − from one to the next. For a branch, just add another wire on the same groove.

```rig
block: p1 create:andesite_casing 0 0 0
block: p2 create:andesite_casing 3 0 0
block: p3 create:andesite_casing 6 0 0
block: a wire_connector[facing=up] 0 1 0
block: b wire_connector[facing=up] 3 1 0
block: c wire_connector[facing=up] 6 1 0
block: bat lead_acid_battery[facing=south] 0 0 1 charge=80
block: l1 incandescent_lamp[facing=up,bulb=120v_60w] 3 0 1
block: l2 incandescent_lamp[facing=up,bulb=120v_60w] 6 0 1
wire: bat.+ a.+ light
wire: bat.- a.- light
wire: a.+ b.+ light
wire: a.- b.- light
wire: b.+ c.+ light
wire: b.- c.- light
wire: b.+ l1.+ light
wire: b.- l1.- light
wire: c.+ l2.+ light
wire: c.- l2.- light
read: l1.volts | Near lamp
read: l2.volts | Far lamp
caption: Two lamps on one line. The far one gets a hair less voltage.
```
