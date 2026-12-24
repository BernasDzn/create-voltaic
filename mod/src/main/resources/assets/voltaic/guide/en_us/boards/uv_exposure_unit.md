---
item: uv_exposure_unit
block: uv_exposure_unit[facing=south]
group: make
order: 3
summary: Prints the photomask onto a coated board with ultraviolet light.
tags: uv, light, expose, lamp
see: boards/fabrication
terminals:
  +: 120 V, low at the back. The lamp takes 400 W.
  -: The supply's return.
---
**Right-click** with a laminated board and the photomask it was drilled with. An empty hand takes the board out.

It counts the dose of light, so a sagging supply only makes it slower: 8 seconds at full power. Under 84 V the lamp doesn't strike at all.
