---
title: Schematics
group: use
order: 4
icon: create:schematic
summary: Copy whole installations, wires, boards, settings and all.
tags: schematicannon, blueprint, copy, structure
see: builds/voltaic4
---
A Create schematic keeps:

- every **wire** between the blocks it copies, strung again terminal to terminal
- every **board** with its parts, pins and settings
- every **setting**: fuse and breaker ratings, rheostats, regulator set points, scope leads and knobs, an aerial's bearing

What a block *holds* stays behind: batteries come out new and magnets empty. Wires that lead out of the copied area are left off.

It works with creative **Print**, with a **schematicannon** (each board costs a working card with the same parts in the same places; its colours, labels, values and programs come from the schematic), with structure blocks and with `/clone`.
