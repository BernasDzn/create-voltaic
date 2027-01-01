[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-photocell.png" alt="Photocell (LDR)" width="320" align="right">

**Its resistance falls in the light. Tells day from night.**

Its value is its resistance at 10 lux, a dim room. In full dark it is a couple of hundred times that; in daylight, almost nothing. It sees the sky, the weather, and lamps at the board's own block.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-photocell-10.png" alt="High in the dark. It answers light in hundredths of a second, and dark in seconds.">

*High in the dark. It answers light in hundredths of a second, and dark in seconds.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Get the output above 4 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-photocell-10-b.png" alt="The same circuit, solved">

</details>

| Light | Lux |
|---|---|
| full moon | 0.3 |
| a dim room | 10 |
| a well lit room | 300 |
| overcast day | 10 000 |
| full sun | 100 000 |

It sheds a tenth of a watt, so don't put it straight across a high supply. For something quick, use a [Photodiode](Photodiode).

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-photocell-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | [Light Copper Wire](Wires), Glass Pane, Redstone Dust | Photocell |

## Used to make

[Sun Tracker](Sun-Tracker), [Television Camera](Television-Camera)

## See also

| | |
|---|---|
| **[Photodiode](Photodiode)** | Turns light into current, fast and in exact proportion. |
| **[Phototransistor](Phototransistor)** | A transistor with a window: light is its base current. |
| **[Boards that notice things](Boards-that-notice-things)** | Heat, dark, noise, speed and iron. Five boards that are ready in the drafting table. |
