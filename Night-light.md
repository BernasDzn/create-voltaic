[Challenges](Challenges) › Boards that think

**Off by day, on by night, and nobody throws a switch.**

A [Photocell](Photocell-LDR) has a high resistance in the dark and a low one in the light. With a resistor above it, that becomes a voltage, and a transistor can act on it.

**Build a light that knows when it is dark.**

- [ ] A board with a light sensor runs
- [ ] Its light is out by day
- [ ] It comes on by itself in the dark

<!-- or the next list runs into this one -->

- Show it the light first, then the dark, and don't touch its knobs in between. Wait for dusk, or put a roof over it: it wants a quarter of the light or less.
- Keep its own lamp a few blocks off. A sensor that sees its lamp puts it out again, and on again.
- To switch a street lamp, let the board drive a [Relay](Relay-and-Contactor), or a [Redstone Relay](Redstone-relay) on the board.
- The **Daylight Switch** among the drafting table's saved layouts has a knob for how dark is dark.

<details><summary><b>Show me one that works</b></summary>


<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/challenges-dusk-23.png" alt="In the light the photocell pulls the base down, and the transistor stays off.">

*In the light the photocell pulls the base down, and the transistor stays off.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make it night

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/challenges-dusk-23-b.png" alt="The same circuit, solved">

</details>


</details>

## See also

| | |
|---|---|
| **[Boards that notice things](Boards-that-notice-things)** | Heat, dark, noise, speed and iron. Five boards that are ready in the drafting table. |
| **[Photocell (LDR)](Photocell-LDR)** | Its resistance falls in the light. Tells day from night. |
| **[NPN transistor](NPN-transistor)** | A small current into the base lets a hundred times as much through the collector. |
