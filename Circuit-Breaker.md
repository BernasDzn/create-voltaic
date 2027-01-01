[Wiring and protection](Wiring-and-protection) › Protection

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-circuit_breaker.png" alt="Circuit Breaker" width="320" align="right">

**Trips on overcurrent and closes again at a pull of its lever, or a redstone pulse.**

- **Right-click with an empty hand** to close or open it. A new one is **open**.
- **Hold right-click on it and drag** to change the trip setting: 10, 20, 40, 60, 100 or 160 A.
- A **rising redstone signal closes it**. Redstone never opens it.
- A comparator reads how close it is to tripping: put a lamp on it for a warning.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-circuit_breaker-18.png" alt="Close it, then overload it. Close it again once the load is back to normal.">

*Close it, then overload it. Close it again once the load is back to normal.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make it trip

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-circuit_breaker-18-b.png" alt="The same circuit, solved">

</details>

A fuse is cheaper; a breaker is for places you would rather not climb to with a fuse in hand. It is also what you use to [join two alternators](Two-alternators-on-one-line).

## Terminals

| Terminal | What it is for |
|---|---|
| **line** | The brass post on top. Bring the supply here. |
| **load** | The brass post underneath. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-circuit_breaker-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 2 × Copper Sheet, Lever, 4 × Smooth Stone, Redstone Dust, Iron Sheet | Circuit Breaker |

## See also

| | |
|---|---|
| **[Fuse Box](Fuse-Box)** | A thin wire that melts before yours do. |
| **[Earth Leakage Breaker](Earth-Leakage-Breaker)** | Trips in a blink when current goes out and doesn't come back. It saves people. |
| **[Two alternators on one line](Two-alternators-on-one-line)** | Bring the second one to the same speed and the same moment, then join them. |
