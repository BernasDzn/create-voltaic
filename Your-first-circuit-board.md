[Lessons](Lessons) › Your own boards

**An LED, a resistor and four traces. Draw it, make it, lay it down.**

Boards are for everything too small for blocks: a light that blinks, a lock that opens to a code, a radio. They run on a few volts and a few thousandths of an amp.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/learn-first_board-12.png" alt="The LED keeps about 2 V for itself. The resistor takes the other 10 V and sets the current.">

*The LED keeps about 2 V for itself. The resistor takes the other 10 V and sets the current.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Give the LED 10 mA

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/learn-first_board-12-b.png" alt="The same circuit, solved">

</details>

## Draw it

1. Open a [Drafting Table](Drafting-Table) and leave **Supply** at 12 V.
2. Pick **VCC** from the list and click a point on the left. Pick **GND** and click another. These become the posts you wire up later.
3. Place a **Resistor**. Its value is at the side: 1k.
4. Place an **LED**, its **A** lead towards the resistor. Turn a part with the R key before you place it.
5. Pick **Trace** and drag from pad to pad, as in the picture.
6. The table runs what you draw. The LED lights up on the screen, or a red note tells you what is missing.

## Make it

In **creative**, print it at the [Creative PCB Table](Circuit-Card). In **survival** it goes through the [fabrication line](The-fabrication-line): a photomask, copper, acid and a hot plate, most of it in machines you already have from Create.

## Lay it down

Place the card on the ground like a plate. Its posts are where you drew the pins. Give it 12 V: + to VCC, − to GND.

## Power for it

> **Warning:** On your 120 V line this board lasts a blink, and it burns out for good. Small boards want a small supply.

The easiest is a [Thermopile](Thermopile) on a lit campfire: 12 V, with nothing that turns. Give it four minutes to warm up. Many boards of this guide run on 12 V as they are.

Logic chips mostly want **5 V**. The **5 V Supply** among the drafting table's saved layouts, group *Power*, makes them from the thermopile's 12 with a [regulator](5-V-regulator-VT7805). Wire the others to its **+5V** and ground. For more than a few watts, a [dynamo that turns slowly](Dynamo#feeding-the-field-yourself) makes 12 V from your water wheel.

## See also

| | |
|---|---|
| **[Drafting Table](Drafting-Table)** | The drawing board, 16 × 16 points. The circuit runs live while you draw it. |
| **[The fabrication line](The-fabrication-line)** | Eleven steps from paper and copper to a tested card, most of them in Create's own machines. |
| **[LED](LED)** | Lights when current flows from A to K. Always give it a resistor. |
