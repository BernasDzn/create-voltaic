---
title: Departure board
group: line
order: 3
icon: seven_segment_display
summary: Four platforms, and a desk that writes their train numbers and reads them back over the same eight wires.
tags: departures, railway, station, platform, train, board, bus, tri-state, memory, display
see: parts/bus_transceiver, parts/octal_flip_flop, parts/octal_buffer
---
```machine
file: departures
```

1. Lever down. The board shows whatever its registers woke up with.
2. Make a train's number at the desk: one key counts the tens, one the ones.
3. Switch to **SET** and press a platform's key. The number appears on that platform.
4. Switch to **LOOK** and hold a platform's key. The desk shows what stands on the board.

## Inside

The eight wires between desk and board are a **bus**: everybody is on them, and one at a time may speak.

| Board | Does |
|---|---|
| Entry | two counters and an [octal buffer](guide:parts/octal_buffer), which lets go of the wires at LOOK |
| Select | a [decoder](guide:parts/dual_decoder_2to4) turns the key into a write line or a read line for one platform |
| Platform, four times | an [octal flip-flop](guide:parts/octal_flip_flop) keeps the number; a [bus transceiver](guide:parts/bus_transceiver) puts it back on the wires when asked |
| Ten digits | two at the desk, eight on the board |

With nobody speaking, a [resistor network](guide:parts/resistor_network) pulls the wires to 0, so an empty desk shows 00.
