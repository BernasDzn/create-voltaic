---
title: Relay and Contactor
item: relay
items: contactor
block: relay[face=wall,facing=south]
group: switch
order: 3
summary: A small current in the coil switches a big one through the contact. The two never touch.
tags: contactor, coil, contact, armature, logic, normally open, normally closed, welded
see: wiring/solenoid_switch, parts/relay
terminals:
  coil+: The coil, 120 V DC. Bottom right.
  coil-: The coil's return. Bottom left.
  line: The contact, top right. It goes into one wire of the switched circuit.
  load: The contact's other side, top left.
---
| | Coil | Contact |
|---|---|---|
| [Relay](item:voltaic:relay) | 120 V DC, 3 W | 10 A |
| [Contactor](item:voltaic:contactor) | 120 V DC, 30 W | 100 A |

Coil and contact can be on different circuits, voltages, even AC and DC. A push button can switch a 2400 V line from across the map.

```rig
block: a lead_acid_battery[facing=south] 0 0 0 charge=80
block: sw knife_switch[facing=east] 1 0 1
block: ry relay[face=wall,facing=south] 2 1 0
block: b lead_acid_battery[facing=south] 4 0 0 charge=80
block: lamp incandescent_lamp[facing=up,bulb=120v_100w] 4 0 1
wall:
wire: a.+ sw.line light
wire: sw.load ry.coil+ light
wire: ry.coil- a.- light
wire: b.+ ry.line light
wire: ry.load lamp.+ light
wire: lamp.- b.- light
toggle: sw.closed | Coil switch
read: ry.coil.amps | Coil current
read: ry.amps | Contact current
goal: Light the lamp through the relay | ry.pulled > 0 and lamp.brightness > 0.5
solve: sw.closed=1 wait=2
caption: Two batteries, two circuits. A few milliamps on the left switch the lamp on the right.
```

- It pulls in at about 70 % of the coil's voltage and lets go at about 35 %. In between it stays where it was, so it never chatters.
- **Hold right-click on it and drag** to set the contact to **normally open**, **normally closed** or **cut-out**.
- A **cut-out** belongs between a dynamo and its battery. It closes only while its line side stands above its load side, and half an amp flowing back opens it. [How to wire one](guide:builds/charging).
- Overload the contact and it can **weld shut**. **Sneak-right-click with an empty hand** files it apart.
- It gives redstone 15 while pulled in. A comparator reads the coil current.
