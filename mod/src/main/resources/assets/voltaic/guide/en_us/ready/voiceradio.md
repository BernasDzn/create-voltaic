---
title: Voice radio
group: door
order: 5
icon: aerial_mast
summary: Two stations, no wires between them. Talk into one and it comes out of the other, both ways at the same time.
tags: radio, voice, full duplex, two way, telephone, phone, walkie talkie, intercom, wireless, talk, speak, microphone, transceiver, transmitter, receiver
see: ready/voicerelay, ready/taperadio, ready/intercom, parts/microphone, parts/quartz, radio/aerials
---
```machine
file: voiceradio
```

Like a telephone, both sides can talk at once. There is no key to hold down.

1. Both levers down. The amber lamps light, and so do the red **ON AIR** ones.
2. When a station receives the other one, its green **HEARD** lamp lights.
3. Talk near one, and it comes out of the other's speaker about half a second later. **VOL** sets how loud.

Your own voice needs [Simple Voice Chat](guide:parts/microphone#your-own-voice). Without it, everything else still goes across: footsteps, animals, note blocks, rain.

## Putting them apart

A red station and a blue one belong together: red only hears blue, and blue only red. These are one of each, to print where you want them.

```machine
file: voiceradio_red
```

```machine
file: voiceradio_blue
```

They reach each other over 5,000 blocks, and 9,000 with a [relay](guide:ready/voicerelay) half way. Nearer than about 100 blocks a loud voice comes out hoarse: turn **TUNE** away from the highest needle, as it is on the pair above. Both ends have to be loaded, as with everything in Minecraft. If you are alone, or far from one of them, keep its chunk loaded, with `/forceload add` for one.

> [!TIP]
> **Trying it alone.** Put a [Jukebox](item:minecraft:jukebox) with a disc beside one station, or a [voice recorder](guide:ready/recorder) with something you said, and walk to the other.

> [!NOTE]
> Red and blue have only these two frequencies. A second pair within reach talks into the first: everybody hears everybody of the other colour, the strongest best.

## If you change a mast

Each station has two: the sender's stands behind the **TUNE** knob and the receiver's behind the lever. A lower mast doesn't carry as far. After any change to the sender's, turn **TUNE** until its needle stands highest. The receiver needs no tuning.

## Inside

| Board | Does |
|---|---|
| Voice | a [carbon microphone](guide:parts/microphone) and a [JFET op-amp](guide:parts/opamp_jfet) that makes 100 times more of it, an [audio amplifier](guide:parts/audio_amp) with the speaker, and a transistor that keeps the speaker quiet while nobody is there |
| Sender | a [quartz](guide:parts/quartz) swings 2.8 million times a second in the red station, 3.4 million in the blue one. The transistor that drives the aerial gets its supply through another, which follows the voice: the carrier grows and shrinks with it |
| Receiver | a tuned circuit, a [JFET](guide:parts/jfet), a quartz of the *other* station's frequency, a transistor, and two [crystals](guide:parts/crystal) that take the voice off the carrier |

That second quartz is what lets a station listen while it talks. Its own sender is thousands of times stronger than the one far away, but on another frequency, and the quartz lets only a few thousand swings to either side of its own through. The [tape radio](guide:ready/taperadio) has one frequency for both sides, so there only one can send at a time.
