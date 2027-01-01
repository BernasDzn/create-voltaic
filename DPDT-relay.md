[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-relay_dpdt.png" alt="DPDT relay" width="320" align="right">

**One coil, two sets of contacts.**

Two switches that move together. Two things it does that a single one can't:

- **Reverse a motor.** Cross the outer contacts of the two sets, supply on the outside, motor on the two COMs.
- **Remember.** Feed the coil through one of its own contacts and it holds itself in after the button is let go, while the other set does the work.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-relay_dpdt-19.png" alt="The first set feeds the coil, so one press is enough. Open the switch to let it go.">

*The first set feeds the coil, so one press is enough. Open the switch to let it go.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Light the LED and let go of the button

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-relay_dpdt-19-b.png" alt="The same circuit, solved">

</details>

## Leads

| Lead | What it is for |
|---|---|
| **+** | The coil. |
| **-** | The coil's other end. |
| **COM** | The moving contact of each set. |
| **NO** | Joined to its COM while the coil pulls. |
| **NC** | Joined to its COM while it doesn't. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-relay_dpdt-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Signal Relay, 2 × Copper Nugget | DPDT Relay |

## See also

| | |
|---|---|
| **[Relay](Relay)** | A coil that pulls a switch over. Its contacts are a separate circuit. |
| **[Motor driver (VT293)](Motor-driver-VT293)** | Two H-bridges: run two motors forwards, backwards or not at all. |
