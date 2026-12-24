---
item: knife_switch
block: knife_switch[facing=south,open=false]
group: switch
order: 1
summary: Opens and closes a circuit by hand.
tags: switch, lever, on, off
terminals:
  line: The hinge. Bring the supply here, so the open blades are dead.
  load: The jaws, towards what it switches.
---
Put it on a floor, wall or ceiling; on a floor the jaws point the way you face. **Right-click with an empty hand** to throw it.

It goes into one wire, normally the + side.

```rig
block: bat lead_acid_battery[facing=south] 0 0 0 charge=80
block: sw knife_switch[facing=east] 2 0 0
block: lamp incandescent_lamp[facing=up,bulb=120v_60w] 4 0 0
wire: bat.+ sw.line light
wire: sw.load lamp.+ light
wire: lamp.- bat.- light
toggle: sw.closed | Knife switch
read: lamp.amps | Current
goal: Light the lamp | lamp.brightness > 0.5
solve: sw.closed=1 wait=2
caption: Click the switch itself, or the button.
```

It doesn't protect anything: it carries whatever you put through it until the wires give up. For redstone, use a [Solenoid Switch](item:voltaic:solenoid_switch).
