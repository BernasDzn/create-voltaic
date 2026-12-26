---
title: How far it reaches
group: basics
order: 6
icon: minecraft:compass
summary: How a signal fades with distance, how far each radio gets, and what to do about it.
tags: range, distance, reach, far, fade, weak, signal, noise, static, frequency, phase, drift, shift, whistle, interference, tune, extender, booster
see: radio/aerials, radio/relay_station, ready/voicerelay, ready/relay65
---
**Twice as far, half the signal.** That holds from about a hundred blocks on, for every radio and without an end. Close to a mast the frequency matters too: a low one falls faster there, a high one slower. Blocks, hills and water make no difference.

What ends it is the static. That is as strong everywhere, so sooner or later the signal is no more than that, or too weak for the receiver to notice.

| With masts of twelve blocks | Reaches |
|---|---|
| Spark transmitter to a crystal set | 60 blocks |
| Valve transmitter to a one-valve set | 2,000 blocks, 4,000 for a sharp ear |
| [Tape radio](guide:ready/taperadio) | 3,500 blocks |
| [Voltaic-65 with a radio](guide:ready/radio65) | 5,000 blocks |
| [Voice radio](guide:ready/voiceradio) | 5,000 blocks |
| Either of these two with a [relay](guide:ready/voicerelay) half way | 9,000 blocks |

## To get further

1. **Tune the sender.** Turn its **TUNE** until the needle stands highest. Off by a tenth of a turn, a sender loses more than half of its reach.
2. **Raise the sender's mast.** Twice as high reaches twice as far, once it is tuned again. The receiver's helps less: it picks up more of the static too.
3. **Take a higher frequency.** At 2.25 MHz there is a seventh of the static that there is at 620 kHz, and a mast throws out more. That is why the Morse sets give up first.
4. **Put a relay between them.** There is one for [voices](guide:ready/voicerelay), one for [computers](guide:ready/relay65), and one to build for [Morse](guide:radio/relay_station).

## Does the frequency change on the way?

No. What a sender sends on is what arrives, however far away. But three things look like it:

- **Tuned too near.** Within about 40 blocks a strong sender drags a one-valve set along: a whistle of 300 is one of 240 right beside the mast. Walk away and it creeps up to where you had tuned it. So tune a set where it will stand.
- **Two on one frequency.** The waves of a sender turn once round every wavelength: 484 blocks at 620 kHz, 133 at 2.25 MHz. With one sender nobody can tell. With two on the same frequency they add up in one place, and a quarter of a wavelength further they cancel. There a station goes quiet that is loud on both sides of it. Give each its own frequency.
- **A drifting whistle.** Two senders that are nearly on one frequency whistle against each other in every receiver, and the pitch is the difference between them.

> [!TIP]
> Goggles on a radio board show what its aerial hears, in volts. Walk away with a receiver, look every hundred blocks, and you can draw the curve yourself.
