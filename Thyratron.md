[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-thyratron.png" alt="Thyratron" width="320" align="right">

**A gas-filled valve that fires and won't let go. The valve's answer to an SCR.**

While the grid is negative enough nothing happens. The moment it isn't, the gas lights up and the [anode](Glossary#anode) falls to about 15 V. The grid has now lost all say. Only when the anode current stops does it go out.

Its value is how many anode volts one grid volt holds back.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-thyratron-17.png" alt="Switch on the supply, raise the grid until it fires, then try to stop it with the grid.">

*Switch on the supply, raise the grid until it fires, then try to stop it with the grid.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Fire it, then take the grid back down

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-thyratron-17-b.png" alt="The same circuit, solved">

</details>

On AC it goes out by itself at every zero, and fires again when the grid allows. That is a dimmer.

## Leads

| Lead | What it is for |
|---|---|
| **A** | Anode. To the supply through the load. |
| **G** | Grid. Negative holds it off; let it rise and it fires. |
| **K** | Cathode. |
| **H** | Heater, 6.3 V between the two. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-thyratron-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Electron Tube, Glowstone Dust, Copper Nugget | Thyratron |

## See also

| | |
|---|---|
| **[Thyristor (SCR)](Thyristor-SCR)** | A diode that waits for a pulse on its gate, then stays on until its current stops. |
| **[Neon bulb](Neon-bulb)** | Dark until it strikes, then glows orange and stays lit. Blinks by itself with two more parts. |
| **[Triode](Triode)** | The first amplifier: a hot wire, a plate and a grid between them that holds the current back. |
