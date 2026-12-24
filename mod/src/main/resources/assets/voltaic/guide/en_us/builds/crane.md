---
title: A crane that holds without power
group: motion
order: 2
icon: lifting_magnet
summary: A lifting magnet on a rope pulley or a gantry. Grab, carry, let go.
tags: crane, magnet, gantry, rope pulley, lift, iron
see: machines/lifting_magnet, machines/electromagnet, builds/ward_leonard
---
A contraption takes its blocks off the wires, and an [Electromagnet](item:voltaic:electromagnet) drops its load that instant. A [Lifting Magnet](item:voltaic:lifting_magnet) needs only a pulse to grab and another to let go. In between it holds by itself.

**You need:** a gantry carriage or a rope pulley, the magnet beneath it with its face down, a battery or a dynamo, two switches.

```rig
block: bat lead_acid_battery[facing=south] 0 0 1 charge=90
block: g knife_switch[facing=east] 2 0 1
block: r knife_switch[facing=east] 2 0 2
block: pulley create:rope_pulley[axis=x] 5 4 0
block: _ create:rope 5 3 0
block: mag lifting_magnet[facing=down] 5 2 0 gap=0
block: _ minecraft:iron_block 5 1 0
wire: bat.+ g.line
wire: bat.+ r.line
wire: g.load mag.grab+
wire: r.load mag.release+
wire: mag.grab- bat.-
wire: mag.release- bat.-
tall: 190
toggle: g.closed | Grab
toggle: r.closed | Release
read: mag.magnetised | Magnetised, %
goal: Grab, and take the power away | mag.magnetised > 80 and g.closed < 1
solve: g.closed=1 wait=5
solve: g.closed=0 wait=1
caption: Hold the switch for about four seconds, then open it. The magnet stays as it is.
```

1. Lower the magnet until it **touches** the iron. A gap of a centimetre and there is hardly any pull.
2. Close **grab** until the flag on top turns red, about four seconds. Open it.
3. Lift, move, set down.
4. Close **release** the same way.

It carries the block that touches its face. Its wires stay with their blocks and string themselves again where it comes to rest, if that is within 24 blocks.

**By itself:** a relay for each winding instead of the switches, and a Redstone Link on each relay.
