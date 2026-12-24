---
title: Radio call bell
group: door
order: 4
icon: aerial_mast
summary: A button at the gate and a bell at the house, with nothing but air between them.
tags: radio, bell, doorbell, wireless, transmitter, receiver, crystal, quartz, aerial, remote
see: parts/quartz, radio/index, parts/rf_ammeter
---
```machine
file: radiobell
```

It is always on. Press **RING** at the sender, and the bell on the other post rings for a second.

- The two posts are one schematic. Save it, print it, and carry one of them off: [aerials](item:voltaic:aerial_mast), [insulator](item:voltaic:aerial_insulator) and earth stake go with it.
- Further away, tune it: **TUNE** on the sender for the most on its ammeter, then TUNE on the receiver for the lamp. Both come set for each other.

## Inside

| Board | Does |
|---|---|
| Sender | a [quartz](guide:parts/quartz) that swings 620,000 times a second between a [JFET](guide:parts/jfet)'s legs, a transistor behind it, and a [coil](guide:parts/coil) that makes a short aerial seem long |
| Receiver | a tuned circuit, a [crystal detector](guide:parts/crystal) and four transistors. The carrier's own strength switches them |

A redstone comparator behind the receiver reads it and rings the bell. Put anything else there: a door, a lamp, a train signal.
