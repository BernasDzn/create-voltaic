---
title: Slot machine
group: sums
order: 4
icon: minecraft:gold_nugget
summary: Three reels that stop one after another. Two alike pay a coin, three alike a stream of them.
tags: slot machine, gamble, casino, random, reels, jackpot, dropper, coins
see: parts/magnitude_comparator, parts/scr, parts/hex_schmitt
---
```machine
file: slots
```

1. Fill the **dropper** under the reels with what it should pay out.
2. Lever down.
3. **SPIN**, and wait for the third reel.

Two neighbours alike pay one item, three alike keep it paying for a few seconds and light WINNER until the next spin.

## Inside

| Board | Does |
|---|---|
| Times | one press gives three pulses, the second longer than the first and the third longer still: up to five seconds |
| Reel, three times | a [Schmitt trigger](guide:parts/hex_schmitt) oscillator that runs while its pulse lasts, and a [decade counter](guide:parts/decade_counter) that it turns |
| Judge | two [magnitude comparators](guide:parts/magnitude_comparator) look at neighbours |
| Cashier | a pulse for the comparator behind the dropper |
| Winner | a [thyristor](guide:parts/scr): fired once, it keeps its lamps lit by itself until the spin takes its current away |

Where does the chance come from? From you. A slow wave goes up and down on the Times board all the while, five seconds from top to top, and the moment you press decides where on it the spin begins. Higher up, the reels run longer.
