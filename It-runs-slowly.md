[Something is wrong](Something-is-wrong) › Speed

**Goggles say a circuit runs behind real time. What costs the most, and what to do about it.**

When a circuit takes longer to work out than it should last, it runs in slow motion. Nothing breaks, and nothing goes wrong in it. But clocks tick slowly and radio words get garbled.

Boards that signal each other slow down together. A machine of many boards waits for the slowest of them, so it does everything it should, only later. A board that only shares a supply with it goes on at its own pace.

What costs the most, first to last:

1. **Sparks.** Keep a spark transmitter to a few hundred sparks a second, and don't leave it keyed.
2. **High frequencies on big networks.** A creative AC source at 5 kHz on a network of fifty blocks is a lot of work. Put it on a small circuit of its own.
3. **Anything that switches fast and touches everything.** Relays and buzzers on the same supply as a computer disturb the whole network with each click. Give them a supply of their own. A relay's coil and its contact are separate circuits: use that.
4. **Many radio sets that oscillate** within hearing of each other.

What costs hardly anything: long lines, lamps, batteries, large steady networks.

**Operators:** `/voltaic grid` lists the circuits in this dimension, and names the boards that can't keep up. [More commands](Commands-for-operators).

## See also

| | |
|---|---|
| **[What the mod works out](What-the-mod-works-out)** | How the simulation runs, and what that means for what you build. |
