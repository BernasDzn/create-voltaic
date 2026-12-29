---
item: television_camera
block: television_camera[facing=north]
group: television
order: 1
summary: It looks at the world where you point it, and gives a picture and the sound on two wires.
tags: television, tv, camera, film, picture, view, watch, lens, zoom, viewfinder, security, cctv, surveillance
see: radio/television_set, radio/television_transmitter, ready/studio
terminals:
  mains_a: 120 volts, AC or DC, either way round. It draws 40 W.
  mains_b: The other side of the mains.
  picture_out_a: The picture with the sound on it. To a set's or a transmitter's picture in.
  picture_out_b: The other wire of that pair.
---
Put it down and it looks where you do. **Right-click** it and it turns to where you are looking now. The picture is in its viewfinder, at the back.

**Hold right-click and drag** to turn the lens, from 90 degrees wide down to 8.

The red lamp on top says that it is live. Its valves take a few seconds to warm up.

## To a set by wire

Power both from 120 volts. Join **picture out** to **picture in**, two wires, either way round, and turn the set's first knob to **Picture socket**. That is a watched door, a view of the reactor hall, or an eye on the farm.

Several sets can hang on one camera. The signal is shared among them, and they make up for it. Two cameras on one pair show both pictures at once: a [Knife Switch](item:voltaic:knife_switch) for each lets you choose.

To reach further than a wire does, take a [transmitter](guide:radio/television_transmitter).

## What it sees

Blocks, creatures, players, moving trains, water, the sky, and the screens of other sets, 96 blocks far. It sees them as your game draws them, whatever mods and resource packs you have. The first time something new comes into view, it is only a plain shape for a moment, until your game has told it how it looks.

It is a little slow in the dark, as the tubes of its time were. Something bright that moves leaves a trail. By night it turns itself up, and you see grain.

It hears what is within reach of its microphone, and with [Simple Voice Chat](guide:parts/microphone#your-own-voice) it hears you.

> [!TIP]
> Point a camera at the set that shows its picture.

## What is on the wire

One volt for white, 0.3 for black, and none at all for a pulse before every line that tells the set to start the next one. Every tick is one field of 62 and a half lines, half of the picture. Put an [oscilloscope](guide:instruments/oscilloscope) on the pair and you see them go by.

It has a microphone in front, and the sound goes along on the same two wires. A set that plays right beside its own camera is heard by it again, round and round, until it howls. Turn that set's volume down.

A camera looks only while somebody watches what it sees.
