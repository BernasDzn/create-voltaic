[Wiring and protection](Wiring-and-protection) › Earthing

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-earth_leakage_breaker.png" alt="Earth Leakage Breaker" width="320" align="right">

**Trips in a blink when current goes out and doesn't come back. It saves people.**

Both wires of the circuit go through one iron core. If everything that goes out comes back, the core sees nothing. Whatever leaks away through a wet machine, or through you, is missing on the way back, and at about three quarters of the setting it trips: in 45 ms, and under 20 for a big leak.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-earth_leakage_breaker-17.png" alt="The motor's frame has its own stake. A few amps through the soil would never blow a fuse, but they trip this.">

*The motor's frame has its own stake. A few amps through the soil would never blow a fuse, but they trip this.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Trip it with a fault on the motor

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-earth_leakage_breaker-17-b.png" alt="The same circuit, solved">

</details>

- **Right-click with an empty hand** throws it on or off. A new one is off.
- **Sneak-right-click while it is on** presses the test button. It must trip; if it doesn't, it is dead or wired wrong.
- **Hold right-click on it and drag** to change the setting: **30 mA** to protect people, 100 or 300 mA to protect against fire.
- A comparator reads the [leakage](Glossary#leakage) against the setting, so a lamp can warn you about a damp machine.

> **Important:** It doesn't trip on overload. Keep a fuse or a circuit breaker in the same circuit.

## Terminals

| Terminal | What it is for |
|---|---|
| **Line in** | The supply's line, on top. |
| **Neutral in** | The supply's neutral, on top. |
| **Line out** | The line to the load, underneath. |
| **Neutral out** | The neutral from the load. It must come back through here. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-earth_leakage_breaker-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | Lever, 2 × Iron Sheet, [Light Copper Wire](Wires), 2 × Copper Sheet, Stone Button | Earth Leakage Breaker |

## See also

| | |
|---|---|
| **[Earthing](Earthing)** | Join your network and your machines' frames to the ground, so a fault trips something instead of waiting for you. |
| **[Circuit Breaker](Circuit-Breaker)** | Trips on overcurrent and closes again at a pull of its lever, or a redstone pulse. |
