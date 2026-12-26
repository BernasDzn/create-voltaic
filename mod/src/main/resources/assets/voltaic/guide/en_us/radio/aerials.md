---
title: Aerial and earth
item: aerial_mast
items: aerial_insulator
block: aerial_mast
group: basics
order: 1
summary: Get a wire up high, and a rod in the ground. Half of a station's range is here.
tags: antenna, mast, insulator, height, range, ground
see: radio/range, wiring/earthing, radio/loop_aerial
---
Every radio board has an **AERIAL** and an **EARTH** post.

1. Stack [Aerial Masts](item:voltaic:aerial_mast) and cap them with an [Aerial Insulator](item:voltaic:aerial_insulator).
2. Wire the board's AERIAL post up to the insulator. Carry on from insulator to insulator if you want a longer one: **all the wire beyond the board is the aerial**, and it counts where it really runs.
3. Drive an [Earth Stake](item:voltaic:earth_stake) into good ground beside the station and wire EARTH to it.

```view
block: aerial_mast, aerial_insulator[facing=up], earth_stake
```

| Better | Because |
|---|---|
| higher | height counts most, for sending and hearing |
| longer | more wire, more signal |
| wet, deep soil under the stake | the earth's resistance eats the power you send |

Insulators also go on walls and ceilings: the lead-in of a house, the end of a wire under a beam. The mast itself carries nothing.

How far that carries is under [How far it reaches](guide:radio/range). Goggles on the board show what its aerial hears.
