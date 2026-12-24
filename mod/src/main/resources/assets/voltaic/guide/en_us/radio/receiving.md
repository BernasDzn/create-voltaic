---
title: Receivers
group: basics
order: 3
icon: headphones
summary: From a crystal set that needs no supply to a valve set that hears across the map.
tags: crystal, coherer, regenerative, headphones, tuning, reaction, amplifier
see: radio/transmitting, radio/aerials, parts/crystal, parts/coupler
---
| Layout | Supply | Hears |
|---|---|---|
| **Crystal Set** | none | the buzz of a spark transmitter |
| **Coherer Receiver** | 6 V | taps its hammer when a spark transmitter keys within about 50 blocks |
| **One-Valve Receiver** | 22.5 V and 6.3 V | everything, near and far |
| **Loop Receiver** | 22.5 V and 6.3 V | the same on a [Loop Aerial](item:voltaic:loop_aerial), for finding directions |
| **Crystal Carrier Receiver** | 5 V | a valve carrier within about 60 blocks, straight to a logic level |
| **Audio Amplifier** | 12 V | drives a [Horn Loudspeaker](item:voltaic:horn_speaker) from a receiver's OUT 1 |

## Tuning a one-valve set

Two knobs: the **tuning capacitor** picks the frequency, the **reaction** (the RF coupler) feeds the valve's output back to its input.

1. Turn the reaction up until the headphones hiss, then whistle. Back off to where it *just* starts, about 6 %. That is where it hears best.
2. Sweep the tuning slowly while the transmitter is keyed. Hold right-click on a knob and drag: slowly moves it a thousandth at a time, quickly sweeps.
3. A whistle falls in pitch, stops, and rises again. In the middle you are exactly on the station and hear nothing. Go a tap to one side.

The headphones are heard within about 5 blocks of the board. A nanowatt is loud to them.

> [!TIP]
> No whistle anywhere? Check the heater's 6.3 V first, then the aerial and earth, then that the reaction is far enough up to oscillate at all: touch the tuning and listen for the hiss to change.
