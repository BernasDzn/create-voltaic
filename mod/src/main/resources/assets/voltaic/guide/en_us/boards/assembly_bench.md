---
item: assembly_bench
block: assembly_bench[facing=south]
group: make
order: 4
summary: Places the parts and solders them in.
tags: solder, components, assemble, tray
see: boards/fabrication, parts/index
terminals:
  +: 120 V for the solder pot, 300 W. Low at the back.
  -: The supply's return.
---
**Right-click** with parts to fill its tray, and with a masked board to put it in the jig. With no board in, an empty hand takes parts back. It tells you what it is short of.

The solder has to reach 230 °C first, and the pot only heats with a board in the jig. Give it a minute. Solder that isn't hot leaves bad joints.

A [mechanical arm](guide:create/automation) or a funnel can keep the tray full.
