[Board parts](Board-parts)

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_buffer.png" alt="Quad three-state buffer (VT4125)" width="320" align="right">

**Four buffers that can let go of their outputs, so several can share a wire.**

An ordinary output is always either high or low. This one has a third state: **nothing**. With /OE high it lets go, as if it weren't there, and something else can have the wire.

| /OE | A | Y |
|---|---|---|
| 0 | 0 | 0 |
| 0 | 1 | 1 |
| 1 | either | lets go |

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_buffer-20.png" alt="Green means it pushes up, red that it pulls down. When it lets go, current runs through both and they glow faintly together.">

*Green means it pushes up, red that it pulls down. When it lets go, current runs through both and they glow faintly together.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Make it let go

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_buffer-20-b.png" alt="The same circuit, solved">

</details>

## Wiring it

Join the outputs of several buffers to one line and pull **one** /OE low at a time. That is a bus. Two at once, one high and one low, fight each other through nothing but their transistors.

Give the line a [pull-up](Resistor-network) if it must read as something while nobody drives it.

## Leads

| Lead | What it is for |
|---|---|
| **VCC** | Supply, 3 to 15 V. |
| **GND** | Ground. |
| **1/OE** | Low: 1Y follows 1A. High: 1Y lets go. |
| **1A** | First buffer's input; the others are numbered 2 to 4. |
| **1Y** | First buffer's output. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/parts-quad_buffer-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Stonecutter | [CMOS Wafer](Materials-and-baths) | 4 × Quad Three-State Buffer (VT4125) |
