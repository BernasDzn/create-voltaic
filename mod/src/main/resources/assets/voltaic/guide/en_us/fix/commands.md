---
title: Commands for operators
group: server
order: 2
icon: minecraft:command_block
summary: Look into circuits and string wires without a spool.
tags: command, op, debug, probe, connect, grid, test
see: fix/slow, instruments/oscilloscope
---
| Command | It does |
|---|---|
| `/voltaic grid` | lists the circuits in this dimension, and names the boards that run in slow motion |
| `/voltaic connect <from> <terminal> <to> <terminal> [light, medium or heavy]` | strings one wire |
| `/voltaic job <structure> [fault]` | sets down a machine with a [repair order](guide:fix/repair_jobs) where you stand, with a fault of your choice or by chance |
| `/voltaic probe <scope> <channel> voltage <a> <terminal> <b> <terminal>` | puts a scope channel across two terminals |
| `/voltaic probe <scope> <channel> current <a> <terminal>` | puts a scope channel into a wire |

**Terminal numbers.** 0 is + and 1 is −. On a block with two pairs, 2 and 3 are the second pair's + and −. On something that sits in a wire, 0 is the line side and 2 the load side. On a relay, 0 and 1 are the coil, 2 the contact's line and 4 its load.
