[Wiring and protection](Wiring-and-protection) › Protection

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-fuse_box.png" alt="Fuse Box" width="320" align="right">

**A thin wire that melts before yours do.**

Put one in the + wire right after every battery and generator, and rate it at or below what the wire behind it can carry.

- **Hold right-click on it and drag** to change the rating: 2, 5, 10, 20, 40 or 100 A.
- Blown? **Right-click with a Cartridge Fuse.** A mechanical arm with a stack of them does it for you.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-fuse_box-19.png" alt="At 10 A it runs for ever. Turn the load down to a few ohms and watch the fuse's heat climb.">

*At 10 A it runs for ever. Turn the load down to a few ohms and watch the fuse's heat climb.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Blow the fuse

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-fuse_box-19-b.png" alt="The same circuit, solved">

</details>

It heats with the square of the current, so a motor's starting surge passes but a lasting overload doesn't, and a dead short goes at once.

It is too slow for lightning, which is over before it has melted: that takes a [Surge Arrester](Surge-Arrester).

> **Tip:** If it blows again straight away, there is a short. Look for a wire from + to − before you fit a bigger fuse.

## Terminals

| Terminal | What it is for |
|---|---|
| **line** | The gland on top. Bring the supply here. |
| **load** | The gland below, towards the load. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-fuse_box-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 6 × Iron Sheet, 2 × Copper Ingot, Cartridge Fuse | Fuse Box |
| Crafting | 2 × Copper Nugget, Glass Pane | 4 × Cartridge Fuse |

## See also

| | |
|---|---|
| **[Circuit Breaker](Circuit-Breaker)** | Trips on overcurrent and closes again at a pull of its lever, or a redstone pulse. |
| **[Wires](Wires)** | Three gauges of copper. Each carries so many amps before it glows and burns through. |
