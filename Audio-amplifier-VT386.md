[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-audio_amp.png" alt="Audio amplifier (VT386)" width="320" align="right">

**A small amplifier that drives a loudspeaker straight from a few millivolts.**

Two capacitors and a loudspeaker, and there is sound: half a watt or so from 9 V. Its [gain](Glossary#gain) is 20 as it stands, and 200 with a capacitor between its two gain leads.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-audio_amp-17.png" alt="10 mV at 1 kHz goes in. With the switch closed, the third capacitor joins the gain leads.">

*10 mV at 1 kHz goes in. With the switch closed, the third capacitor joins the gain leads.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

## Wiring it

- The output rests at **half the supply**, so the speaker goes behind a capacitor of 220 µF or more. Without it, direct current would push the cone out and cook the coil.
- The inputs are happy at ground. A [volume control](Potentiometer) in front of IN+ needs nothing else.
- 10 µF from VS to ground, close by, stops it from howling on a long supply wire.

## What kills it

More than 18 V, or driving a speaker of less than 4 Ω hard until it overheats.

## Leads

| Lead | What it is for |
|---|---|
| **VS** | Supply, 5 to 16 V. |
| **GND** | Ground. |
| **IN+** | Signal in. |
| **IN-** | The other input, usually ground. |
| **OUT** | To the speaker, through a big capacitor. It rests at half the supply. |
| **GAIN1** | 10 µF from here to GAIN2 makes the gain 200. |
| **GAIN2** | The other end of that capacitor. |
| **BYP** | 10 µF to ground keeps supply hum out. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-audio_amp-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [Bipolar Wafer](Materials-and-baths) | 4 × Audio Amplifier (VT386) |
