[Machines to print](Machines-to-print) › Reckoning and games

**Four buzzers, and whoever is first locks the others out.**

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-quiz-10.png" alt="Quiz podiums, from outside">

<details><summary>Look inside</summary>

<img src="https://raw.githubusercontent.com/wiki/BernasDzn/create-voltaic/images/ready-quiz-10-b.png" alt="Quiz podiums, opened">

</details>

1. Lever down.
2. Four players each take a **BUZZ** key. The first to press gets the lamp and the horn, and the desk shows the number. The other keys are dead.
3. The host's **NEXT** opens the next round.

## Inside

| Board | Does |
|---|---|
| Podium, four times | a key and a lamp |
| First | an [octal latch](Octal-latch-VT4373) that is open until one of its own outputs goes low. That shuts it, so nobody else gets in |
| Number | a [priority encoder](Priority-encoder-VT4148) turns the one line that is low into a number |
| Horn | a [dual timer](Dual-timer-VT556): one half says how long, the other makes the beeps |
| Desk and digit | NEXT, and the number |

The latch closes a few millionths of a second after a key. Two players who press in the same twentieth of a second reach it together, though: then both lamps light, and the desk shows the higher number.

## See also

| | |
|---|---|
| **[Octal latch (VT4373)](Octal-latch-VT4373)** | Eight latches: they follow their inputs, or hold what they last saw. |
| **[Priority encoder (VT4148)](Priority-encoder-VT4148)** | Tells you the number of the highest input that is pulled low. |
