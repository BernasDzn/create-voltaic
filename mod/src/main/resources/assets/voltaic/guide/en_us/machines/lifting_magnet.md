---
item: lifting_magnet
block: lifting_magnet[facing=down]
group: magnet
order: 2
summary: A crane's magnet. One pulse and it holds, with no power, until another pulse lets go.
tags: magnet, crane, gantry, pulley, electropermanent, contraption
see: machines/electromagnet, builds/crane
terminals:
  grab+: The grab winding. A pulse of 120 V for about 4 s magnetises it.
  grab-: The grab winding's return.
  release+: The release winding. The same pulse here lets go.
  release-: The release winding's return.
---
Two magnets sit side by side between steel poles. One can't be changed. The other can be turned round by a pulse through a coil. Turned the same way they add up and grip; turned against each other the flux stays inside and the face lets go.

That is why a contraption can carry it: a plain electromagnet drops its load the moment it leaves the wires, this one doesn't care.

1. Give the **grab** winding 120 V for about four seconds, until the flag on top turns red.
2. Switch off. It holds, for as long as you like.
3. Give the **release** winding the same pulse, and it lets go.

```rig
block: bat lead_acid_battery[facing=south] 0 0 1 charge=90
block: g knife_switch[facing=east] 2 0 1
block: r knife_switch[facing=east] 2 0 2
block: _ minecraft:iron_block 4 1 0
block: mag lifting_magnet[facing=down] 4 2 0 gap=0
wire: bat.+ g.line
wire: bat.+ r.line
wire: g.load mag.grab+
wire: r.load mag.release+
wire: mag.grab- bat.-
wire: mag.release- bat.-
toggle: g.closed | Grab
toggle: r.closed | Release
labels:
read: mag.grab | Grab winding
read: mag.release | Release winding
read: mag.magnetised | Magnetised, %
goal: Magnetise it, then switch off | mag.magnetised > 80 and g.closed < 1
solve: g.closed=1 wait=8
solve: g.closed=0 wait=1
caption: Each winding has its own switch, and both share the return. Watch the flag on top.
```

- One tick of current does nothing. Hold the pulse.
- It grips 28 tonnes in contact, and almost nothing across a gap of a few millimetres.
- Its windings are made for seconds. Left on for minutes they burn out; **sneak-right-click with 8 Light Copper Wire** rewinds them. A magnet that burnt out while holding goes on holding.
- Broken and placed again, it starts released.

[Build a crane with it](guide:builds/crane).
