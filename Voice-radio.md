[Machines to print](Machines-to-print) › Doors and alarms

**Two stations, no wires between them. Talk into one and it comes out of the other, both ways at the same time.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voiceradio-10.png" alt="Voice radio, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voiceradio-10-b.png" alt="Voice radio, opened">

</details>

Like a telephone, both sides can talk at once. There is no key to hold down.

1. Both levers down. The amber lamps light, and so do the red **ON AIR** ones.
2. When a station receives the other one, its green **HEARD** lamp lights.
3. Talk near one, and it comes out of the other's speaker about half a second later. **VOL** sets how loud.

Your own voice needs [Simple Voice Chat](Carbon-microphone#your-own-voice). Without it, everything else still goes across: footsteps, animals, note blocks, rain.

## Putting them apart

A red station and a blue one belong together: red only hears blue, and blue only red. These are one of each, to print where you want them.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voiceradio-26.png" alt="Voice radio, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voiceradio-26-b.png" alt="Voice radio, opened">

</details>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voiceradio-30.png" alt="Voice radio, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voiceradio-30-b.png" alt="Voice radio, opened">

</details>

They reach each other over 5,000 blocks, and 9,000 with a [relay](Voice-relay) half way. Nearer than about 100 blocks a loud voice comes out hoarse: turn **TUNE** away from the highest needle, as it is on the pair above. Both ends have to be loaded, as with everything in Minecraft. If you are alone, or far from one of them, keep its chunk loaded, with `/forceload add` for one.

> **Tip:** **Trying it alone.** Put a Jukebox with a disc beside one station, or a [voice recorder](Voice-recorder) with something you said, and walk to the other.

> **Note:** Red and blue have only these two frequencies. A second pair within reach talks into the first: everybody hears everybody of the other colour, the strongest best.

## If you change a mast

Each station has two: the sender's stands behind the **TUNE** knob and the receiver's behind the lever. A lower mast doesn't carry as far. After any change to the sender's, turn **TUNE** until its needle stands highest. The receiver needs no tuning.

## Inside

| Board | Does |
|---|---|
| Voice | a [carbon microphone](Carbon-microphone) and a [JFET op-amp](Dual-JFET-op-amp-VT072) that makes 100 times more of it, an [audio amplifier](Audio-amplifier-VT386) with the speaker, and a transistor that keeps the speaker quiet while nobody is there |
| Sender | a [quartz](Quartz-crystal) swings 2.8 million times a second in the red station, 3.4 million in the blue one. The transistor that drives the aerial gets its supply through another, which follows the voice: the carrier grows and shrinks with it |
| Receiver | a tuned circuit, a [JFET](Junction-FET), a quartz of the *other* station's frequency, a transistor, and two [crystals](Crystal-detector) that take the voice off the carrier |

That second quartz is what lets a station listen while it talks. Its own sender is thousands of times stronger than the one far away, but on another frequency, and the quartz lets only a few thousand swings to either side of its own through. The [tape radio](Tape-radio) has one frequency for both sides, so there only one can send at a time.

## See also

| | |
|---|---|
| **[Voice relay](Voice-relay)** | Twice the reach for the voice radio. It hears each of two stations and says it again to the other. |
| **[Tape radio](Tape-radio)** | Put a tape in one station, press play, and the other station records it. |
| **[Gatehouse with an intercom](Gatehouse-with-an-intercom)** | Call from outside, talk through the wall, and let the caller in from inside. |
| **[Carbon microphone](Carbon-microphone)** | Carbon grains that squeeze with the sound. It hears what the world sounds like, and with a voice chat mod it hears you. |
| **[Quartz crystal](Quartz-crystal)** | A sliver of quartz that rings at one frequency and holds an oscillator to it. |
| **[Aerial and earth](Aerial-and-earth)** | Get a wire up high, and a rod in the ground. Half of a station's range is here. |
