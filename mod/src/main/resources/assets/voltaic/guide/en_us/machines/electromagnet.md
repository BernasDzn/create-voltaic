---
item: electromagnet
block: electromagnet[facing=down]
group: magnet
order: 1
summary: Pulls iron to its face for as long as the current flows. A trap, a sorter, a separator.
tags: magnet, coil, inductance, ore, separation, sorting
see: machines/lifting_magnet, principles/magnetism
terminals:
  +: On the box at the back. DC only.
  -: The other post.
---
Its pole face points the way you clicked: against a ceiling it hangs face down. Sneak to turn it round, and a **wrench** turns it about the side you click. It holds iron ingots and tools, iron armour and whoever is in it, minecarts, iron golems, anvils and iron blocks. Stone, wood, gold and copper don't feel it.

```rig
block: src creative_dc_source[face=floor,facing=south] 0 0 1 voltage=120
block: sw knife_switch[facing=east] 2 0 1
block: mag electromagnet[facing=down] 3 2 0
block: depot create:depot 3 0 0
wire: src.+ sw.line
wire: sw.load mag.+
wire: mag.- src.-
toggle: sw.closed | Supply
read: mag.amps | Coil current
read: mag.temperature | Coil temperature
plot: mag.amps 0..1 | Coil current, A
span: 8
goal: Fill the coil, then switch it off and wait for the current to die | sw.closed < 1 and mag.amps > 1
solve: sw.closed=1 wait=5
solve: sw.closed=0 wait=0.1
caption: The coil is a huge inductance, so its current climbs over seconds.
```

## What you can build with it

- **A sorter.** Over a belt or depot it lifts the iron off and leaves the rest. Put a funnel or an arm at its side to take the iron away. It holds nine stacks.
- **A trap.** Under a block of sand, gravel or an anvil, it holds it up until you switch off.
- **A brake.** Above rails it catches minecarts.
- **A magnetic separator.** Ore on a belt under it gives up its magnetic grains as iron nuggets. Crushed gold ore, crushed copper ore and sand work well. Zinc ore and red sand are far too weakly magnetic. Each stack gives once.

## Know its limits

- In contact it holds 40 tonnes. A gap of 3 cm and it lets go. Loose items jump from a third of a block away.
- It wants about 2.4 kW: 27 A cold, 20 A once warm.
- Over 200 °C the coil burns open, which takes a lasting overvoltage. **Sneak-right-click with 4 Light Copper Wire** to rewind it.
- Moved by a gantry or a rope pulley it stays wired if the new span is under 24 blocks. But it is dead while it travels: use a [Lifting Magnet](item:voltaic:lifting_magnet) for that.
