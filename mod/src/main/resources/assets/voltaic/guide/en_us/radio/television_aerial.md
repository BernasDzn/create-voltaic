---
item: television_aerial
block: television_aerial[facing=east]
group: television
order: 3
summary: The H on the roof. For sending and for receiving: high up, in the clear, and pointed at the other one.
tags: television, tv, aerial, antenna, mast, roof, reach, range, distance, direction
see: radio/television_transmitter, radio/television_set, radio/range
terminals:
  aerial_a: To a set's or a transmitter's aerial post.
  aerial_b: The other one.
---
The short rod in front takes the wave, the long one behind it throws it back at the short one. So it works about twice as well forwards as backwards, in volts. It points where you face as you put it down; goggles tell you which way, and how high it stands over the land.

## Reach

One [transmitter](guide:radio/television_transmitter), its aerial 16 blocks above the ground and the set's 8 blocks up, pointed at each other over flat land:

| Distance | At the set | The picture |
|---|---|---|
| 1,000 blocks | 5,000 µV | perfect |
| 5,000 blocks | 200 µV | clear |
| 8,000 blocks | 80 µV | a little snow |
| 12,000 blocks | 35 µV | snow, still easy to follow |
| 20,000 blocks | 12 µV | shapes in the snow |

- **Height is everything.** Waves this short run along the ground badly. Twice as high at either end is twice the signal.
- **Hills are in the way.** Behind one there is a half or a third of the signal. Put the aerial on top of it instead.
- **A roof over it** takes away some for every block.

This is different from the [long waves](guide:radio/range) of the other radios, for which hills and height hardly matter.

> [!TIP]
> Turn it with a [Wrench](item:create:wrench) while somebody watches the set, as everybody's father did.

Aerials and stations work in chunks that are loaded. For a station far away, `/forceload add` its chunks.
