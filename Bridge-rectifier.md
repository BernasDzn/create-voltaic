[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bridge.png" alt="Bridge rectifier" width="320" align="right">

**Four diodes in one block that turn AC into DC.**

Whichever AC lead is higher, two of its four diodes steer it to **+** and the other two return through **-**. So both halves of the wave come out the same way up, a hundred humps a second from 50 Hz.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bridge-12.png" alt="The bare bridge gives humps. An electrolytic fills the gaps between them.">

*The bare bridge gives humps. An electrolytic fills the gaps between them.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make it smooth

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bridge-12-b.png" alt="The same circuit, solved">

</details>

## Wiring it

AC to the two **~** leads. **-** is the new ground, so the AC side must not share that ground: feed it from a [transformer](Transformer), as here, or from an alternator of its own. Follow it with an [electrolytic](Electrolytic-capacitor), and a [regulator](5-V-regulator-VT7805) if the volts matter.

## Good to know

The current passes two diodes on its way, so you lose about 1.4 V. Past an amp or two the block gets hot: it sheds 4 W, and at half as much again for a few seconds it fails short.

## Leads

| Lead | What it is for |
|---|---|
| **+** | The positive output. |
| **~** | The two AC leads, either way round. |
| **-** | The negative output, usually ground. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-bridge-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | 4 × Diode, Black Dye | Bridge Rectifier |

## Used to make

[Receiving Coil](Receiving-Coil)
