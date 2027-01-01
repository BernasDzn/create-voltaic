[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-polyfuse.png" alt="Resettable fuse" width="320" align="right">

**A fuse that trips when it gets hot and heals when it cools.**

Below its value, the current it **holds**, it is a small resistance. Past about twice that, it heats until its polymer swells and its resistance jumps a thousandfold. A trickle keeps it hot, so it stays tripped until the power goes off.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-polyfuse-8.png" alt="Trip it, then clear the short. The lamp stays off: click IN1 to cut the power for ten seconds or so, and then back on.">

*Trip it, then clear the short. The lamp stays off: click IN1 to cut the power for ten seconds or so, and then back on.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Trip it

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-polyfuse-8-b.png" alt="The same circuit, solved">

</details>

## Wiring it

In series with the supply, either way round. Choose a value above the normal current.

| | [Glass fuse](Fuse) | Polyfuse |
|---|---|---|
| After a fault | Replace it | Power off, wait, power on |
| When tripped | Open | Still passes a few milliamps |
| At twice its rating | Blows | Trips in seconds |

> **Note:** Tripped is not off. Don't count on it to make a line safe to touch.

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-polyfuse-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | Slimeball, Charcoal, Copper Nugget | 4 × Resettable Fuse |
