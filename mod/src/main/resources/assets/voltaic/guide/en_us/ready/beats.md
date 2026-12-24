---
title: Beat box
group: show
order: 1
icon: minecraft:note_block
summary: Four note blocks play a pattern of eight steps that you set with switches.
tags: music, beat, drum, note block, sequencer, rhythm, pattern, tempo
see: parts/analog_mux, parts/counter_4bit
---
```machine
file: beats
```

1. Lever down, then the switch on the middle board to **RUN**.
2. Each instrument has eight switches, one for each step. Up sounds.
3. **TEMPO** goes from one step a second to five.

It comes with a rock beat in it. The note blocks are in the back. Give a track another voice with another block under its note block, and another pitch by clicking the note block.

## Inside

| Board | Does |
|---|---|
| Tempo | a [timer](guide:parts/timer) with the knob |
| Steps | a [counter](guide:parts/counter_4bit), and eight lamps for where it is |
| Track, four times | an [analog multiplexer](guide:parts/analog_mux) looks at one of its eight switches after another |

A redstone comparator behind each track reads it and rings the note block. Between two steps every track rests for a moment, or two notes in a row would be one.
