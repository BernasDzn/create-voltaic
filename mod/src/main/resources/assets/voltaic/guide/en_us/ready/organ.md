---
title: Colour organ
group: show
order: 2
icon: led_pilot_light
summary: Play its note blocks, and three coloured windows light up with the pitch and the loudness.
tags: colour organ, light organ, music, disco, sound, filter, bass, treble, microphone, note block
see: parts/microphone, parts/jfet, parts/darlington
---
```machine
file: organ
```

1. Lever down.
2. Play the buttons along the front: thirteen notes of a major scale. Low notes light the red window, middle ones the green, high ones the blue.
3. **GAIN** sets how much of the sound it takes.

It hears anything loud enough nearby: put a jukebox beside it. A chord lights more than one window.

## Inside

One board, and nothing on it is a chip.

| Stage | Does |
|---|---|
| Microphone, JFET, NPN | turn the sound into a volt or two |
| Three filters | a transistor each, which two resistors and two capacitors make ring at one pitch and stay quiet at others |
| Three pumps | two diodes and a capacitor hold the peaks |
| Three [Darlingtons](guide:parts/darlington) | give the lights what the capacitor says |

The lights are LEDs. A note is over in a quarter of a second, when a filament has hardly begun to glow.
