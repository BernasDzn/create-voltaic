---
item: horn_speaker
block: horn_speaker[face=floor,facing=south]
group: sound
order: 1
summary: An 8 Ω horn. Plays whatever current runs through it, for everyone within 50 blocks.
tags: loudspeaker, speaker, audio, sound, alarm
see: radio/receiving, bench/function_generator, parts/speaker
terminals:
  +: The voice coil. Either way round.
  -: The coil's other end.
---
Stand it on a floor, hang it on a wall or from a ceiling. About a watt is loud. It is rated 10 W, and held far over that its coil burns open.

- Across a [Function Generator](item:voltaic:creative_function_generator): a clean tone, a siren, a buzz.
- Across an alternator's line, through a transformer: the whine of the grid.
- From a radio: the **Audio Amplifier** layout drives it. Wire OUT 1 and GND 1 to the horn.

> [!NOTE]
> A board only trades voltages with the world twenty times a second, too slowly for sound. So a board plays its audio itself, through its [headphones](guide:parts/headphones) and [loudspeaker](guide:parts/speaker) parts or an amplifier made for the horn.
