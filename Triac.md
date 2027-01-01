[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-triac.png" alt="Triac" width="320" align="right">

**A switch for AC: a gate pulse turns it on until the end of the half cycle, both ways.**

Two [thyristors](Thyristor-SCR) back to back with one gate. It switches a lamp on AC with a gate current of 10 mA, and lets go by itself each time the current passes zero.

Because it lets go, you can choose how late in each half cycle to fire it again. That is what a dimmer does.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-triac-14.png" alt="A bigger resistor makes the gate wait for more voltage, so the triac fires later. Watch the front of each hump go missing.">

*A bigger resistor makes the gate wait for more voltage, so the triac fires later. Watch the front of each hump go missing.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Dim the lamp without putting it out

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-triac-14-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Load between the AC and MT2, MT1 on the other AC line. The gate's current comes from MT2 through a resistor, or from an isolated drive.

## Good to know

A resistor alone can delay the firing by a quarter cycle at most, half brightness or so. Past that it doesn't fire at all, and the lamp goes out.

## What kills it

Heat past 8 W, about 8 A.

## Leads

| Lead | What it is for |
|---|---|
| **G** | Gate. A pulse either way, against MT1, fires it. |
| **MT2** | Main terminal 2, to the load. |
| **MT1** | Main terminal 1, the gate's reference. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-triac-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting, any order | 2 × Thyristor | Triac |
