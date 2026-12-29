---
item: line_selector
block: line_selector[facing=south]
group: telephone
order: 2
summary: The switch of a telephone exchange. One for every telephone, side by side, and a 48 V battery.
tags: telephone, exchange, switchboard, relay, strowger, step by step, selector, line, number, dial, operator
see: radio/telephone, ready/exchange, power/battery
terminals:
  line_a: To the telephone of this line. Either way round will do.
  line_b: The telephone's other wire.
  battery_plus: 48 V, plus. One selector of an exchange is enough.
  battery_minus: 48 V, minus.
---
Every [telephone](guide:radio/telephone) has a selector of its own. Those that stand **side by side or on top of each other, facing the same way**, are one exchange, and pass the battery and every line on to each other through their frames.

Click the left telephone to lift it, dial, and watch the left selector. When the other one rings, lift that.

```rig
block: a telephone[face=floor,facing=south] 0 0 2 number=11 dials=12
block: b telephone[face=floor,facing=south] 3 0 2 number=12 dials=11
block: s1 line_selector[facing=south] 1 0 0 number=11
block: s2 line_selector[facing=south] 2 0 0 number=12
block: bat creative_dc_source[face=floor,facing=south] -1 0 0 voltage=48
wire: a.line_a s1.line_a light
wire: a.line_b s1.line_b light
wire: b.line_a s2.line_a light
wire: b.line_b s2.line_b light
wire: bat.+ s1.battery_plus
wire: bat.- s1.battery_minus
toggle: a.up | Left handset
toggle: a.dial | Dial 12
toggle: b.up | Right handset
read: s1.height | Shaft up, ?
read: s1.amps | From the battery, A
plot: a.volts 0..50 | On the left line, V
goal: Put a call through | s1.talking
solve: a.up=1 wait=1
solve: a.dial=1 wait=3
solve: b.up=1 wait=1
caption: The voltage falls when you lift the handset, and jumps back up with every pulse of the dial.
yaw: -14
```

## An exchange of your own

1. Put up a selector for every telephone, in rows, with their backs free.
2. Bring 48 V to the battery terminals of one of them: four [Lead-Acid Batteries](item:voltaic:lead_acid_battery) in series. It still works on 35 V, when they are nearly flat.
3. Two wires from each selector's line terminals to its telephone. The thinnest will do: over twenty thousand blocks of it, half of the voice still arrives.

The first one is number 11, and each that you add gets the next free number. **Hold right-click on it and drag** for another one, 00 to 99. If a line has that number already, the two swap.

Two exchanges that you join by a selector between them become one. The larger keeps its numbers.

## What you see

| Part | Does |
|---|---|
| Lamp | the line is in use |
| Shaft with a wiper | goes up a step for each pulse of the first digit, then round for each of the second. Where it stands is the line it has found |
| Ten relays | click with every pulse. They see the handset go up, tell one digit from the next, test whether the line is free, ring it, and join the two |

All of it is relays and nothing else, as in the exchanges of a hundred years ago. When the caller hangs up, a relay lets go, then another, and the shaft falls back.

> [!NOTE]
> A handset that is left off its hook gets the engaged tone after half a minute, and after another half the exchange leaves that line alone until somebody hangs up.
