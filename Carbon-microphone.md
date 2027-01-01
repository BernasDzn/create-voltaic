[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-microphone.png" alt="Carbon microphone" width="320" align="right">

**Carbon grains that squeeze with the sound. It hears what the world sounds like, and with a voice chat mod it hears you.**

Sound presses the grains together and their resistance follows the wave. Its value is the resistance at rest.

1. Feed it a few milliamps through a resistor from the supply.
2. Take the signal off through a [capacitor](Capacitor), which leaves the steady part behind.
3. Amplify it: an [op-amp](Dual-op-amp-VT358) or a transistor.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-microphone-14.png" alt="The usual circuit. It is quiet here: lay the board beside a note block to hear it work.">

*The usual circuit. It is quiet here: lay the board beside a note block to hear it work.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

It sheds half a watt. Over a watt it burns.

## What it hears

The real sound, as you would hear it standing there: footsteps, creatures, doors, note blocks, a jukebox, rain on the ground around it, thunder, and the loudspeakers of other boards. Closer is louder. Most things carry 16 blocks, a jukebox 64.

It doesn't hear background music, menus, or the speaker on its own board.

You can be far away: your game listens for it as long as the world around it is loaded, whatever your volume sliders say. With nobody in its dimension there is no game to listen, and it hears plain tones instead.

## Your own voice

With the **Simple Voice Chat** mod installed, every microphone also hears the players who talk near it, you too when you play alone. What it hears is the real sound, so the circuit behind it can amplify it, filter it, record it or send it by radio. A voice reaches 24 blocks, a whisper less. While somebody speaks, the microphone turns everything else down to a fifth; when they stop, it all comes back.

Nothing needs setting up. In multiplayer the server needs that mod as well. Muted, you aren't heard.

Try it with the [voice recorder](Voice-recorder) or the [intercom](Gatehouse-with-an-intercom). Talk to somebody far away over the [voice radio](Voice-radio).

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-microphone-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | [Light Copper Wire](Wires), Charcoal, Iron Nugget, Paper | Carbon Microphone |

## Used to make

[Telephone](Telephone), [Television Camera](Television-Camera)

## See also

| | |
|---|---|
| **[Voice recorder](Voice-recorder)** | Talk to it, wind back, and hear yourself. |
| **[Dual op-amp (VT358)](Dual-op-amp-VT358)** | Two amplifiers that multiply the difference of their inputs by a very large number. |
| **[Loudspeaker](Loudspeaker)** | A small loudspeaker, heard about 25 blocks around. |
| **[Boards that notice things](Boards-that-notice-things)** | Heat, dark, noise, speed and iron. Five boards that are ready in the drafting table. |
