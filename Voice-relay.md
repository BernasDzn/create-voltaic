[Machines to print](Machines-to-print) › Doors and alarms

**Twice the reach for the voice radio. It hears each of two stations and says it again to the other.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voicerelay-10.png" alt="Voice relay, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voicerelay-10-b.png" alt="Voice relay, opened">

</details>

Two [voice radios](Voice-radio) hear each other over 5,000 blocks. With this house between them it is 9,000, and both can still talk at once.

It belongs to the red station and to a **green** one, which takes the place of the blue:

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voicerelay-18.png" alt="Voice relay, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-voicerelay-18-b.png" alt="Voice relay, opened">

</details>

1. Print `voiceradio_red` at one end, `voiceradio_green` at the other, and the relay about half way.
2. All three levers down. On the relay, each half has a green **HEARD** lamp: one lights when red is on the air, the other when green is.
3. Talk at one end. It comes out at the other.

A lamp that stays dark tells you which end to look at. The relay passes on nobody who isn't there: that sender falls silent, so the station at the far end goes dark too.

> **Note:** All three places have to be loaded. When nobody is near, an operator can keep them so with `/forceload add` at their coordinates.

## Why another colour?

A relay can't say something again on the frequency it hears it on. Its own mast is thousands of times stronger than a station far away, and it would hear nothing but itself. So each way through the house has two frequencies:

| From | It hears | It sends |
|---|---|---|
| red | 2.8 MHz | 4.2 MHz, which green listens to |
| green | 5.2 MHz | 3.4 MHz, which red listens to |

That is also why the blue station can stay on. It hears red itself where it is near enough, and never the relay. But red hears blue and the relay on one frequency, and the stronger one wins.

## Placing it

Not nearer than about 300 blocks to either station, or it hears them hoarse. A hill does no good and no harm, since waves pass through blocks here: only the distance counts, and how high the masts are. The four masts are twelve blocks each. After any change to one of the two outer ones at the front, turn the **TUNE** on that side until its needle stands highest.

## Inside

| Board | Does |
|---|---|
| Receiver, two | as in the voice radio: a [quartz](Quartz-crystal) lets one frequency through, and two [crystals](Crystal-detector) take the voice off the carrier |
| Voice Relay, two | a [JFET op-amp](Dual-JFET-op-amp-VT072) makes the voice as large as the sender needs it. Its other half compares the two wires of the receiver, and without a carrier a transistor holds the sender down |
| Sender, two | another quartz, and a transistor whose supply follows the voice |

## See also

| | |
|---|---|
| **[Voice radio](Voice-radio)** | Two stations, no wires between them. Talk into one and it comes out of the other, both ways at the same time. |
| **[Relay for computers](Relay-for-computers)** | A hut to put between Voltaic-65s that are too far apart. It says again what it hears, and hands the answers back. |
| **[How far it reaches](How-far-it-reaches)** | How a signal fades with distance, how far each radio gets, and what to do about it. |
