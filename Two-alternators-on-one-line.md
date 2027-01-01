[Things to build](Things-to-build) › Power

**Bring the second one to the same speed and the same moment, then join them.**

Two alternators on one line are like two cogs that already turn. Mesh them while their teeth line up and nothing happens. Mesh them any other way and something breaks.

1. An open [Circuit Breaker](Circuit-Breaker) between the running line and the new machine.
2. A [Synchroscope](Synchroscope) across it: the line on the right pair, the new machine on the left pair.
3. Run the new shaft a touch fast. The needle creeps round clockwise.
4. As it comes up to twelve o'[clock](Glossary#clock), close the breaker, and take the shaft back to the same speed as the other.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/builds-synchronising-17.png" alt="Slow the new one until the needle creeps, and close as it passes the top. Then try it at the bottom.">

*Slow the new one until the needle creeps, and close as it passes the top. Then try it at the bottom.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

**Let it do it itself:** a comparator reads 15 from the synchroscope when the two are in phase. Run that into the breaker, which closes on a rising signal, and it joins them at the right moment every time.

**Sharing the load.** Once joined they turn as one. How much each gives depends on how hard its shaft pushes, and the [field rheostat](Alternator) decides which of them supplies the current that [does no work](Power-factor).

## See also

| | |
|---|---|
| **[Synchroscope](Synchroscope)** | Shows how far apart two AC lines are, and which one is fast. |
| **[Alternator](Alternator)** | Makes 2400 V AC at 50 Hz, up to 40 kVA. 3 × 3 × 2 blocks. |
| **[Alternating current](Alternating-current)** | It swings to and fro fifty times a second. What the numbers mean when nothing stands still. |
