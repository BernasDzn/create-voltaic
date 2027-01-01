[Wiring and protection](Wiring-and-protection) › Switches

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-resistor_bank.png" alt="Resistor Bank" width="320" align="right">

**A cast-iron resistor for limiting current and slowing motors. Gets hot.**

It goes [in series](Glossary#series): what it holds back it turns into heat, and it glows when that is a lot.

- **Hold right-click on it and drag** to set 0.5, 1, 2, 5, 10, 20, 50 or 100 Ω.
- **Redstone** shorts out sections: the stronger the signal, the lower the resistance, down to almost nothing at 15.

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-resistor_bank-18.png" alt="As a dimmer it works, and wastes what it takes.">

*As a dimmer it works, and wastes what it takes.*<br><sub>In the game's guide (<kbd>H</kbd>) this circuit runs: work it yourself, and break it for free.</sub>

- [ ] **Try:** Dim the lamp to under 60 V

<details><summary>Show the answer</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-resistor_bank-18-b.png" alt="The same circuit, solved">

</details>

> **Note:** It is not a load by itself: across a supply it draws whatever its ohms allow. For a dummy load use [Electric Heaters](Electric-Heater). For smooth speed control without the waste, use a [Ward Leonard drive](A-drive-with-a-handle).

## Terminals

| Terminal | What it is for |
|---|---|
| **line** | One stud on top. |
| **load** | The other. Either way round. |
| **Earth (frame)** | The iron frame. |

## Making it

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/wiring-resistor_bank-recipe.png" alt="Recipe">

| How | Takes | Makes |
|---|---|---|
| Crafting | 4 × Iron Sheet, 4 × Iron Bars, Copper Ingot | Resistor Bank |
