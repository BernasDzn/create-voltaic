---
title: Quiz podiums
group: sums
order: 3
icon: horn_speaker
summary: Four buzzers, and whoever is first locks the others out.
tags: quiz, buzzer, game, first, lockout, podium, latch
see: parts/octal_latch, parts/priority_encoder
---
```machine
file: quiz
```

1. Lever down.
2. Four players each take a **BUZZ** key. The first to press gets the lamp and the horn, and the desk shows the number. The other keys are dead.
3. The host's **NEXT** opens the next round.

## Inside

| Board | Does |
|---|---|
| Podium, four times | a key and a lamp |
| First | an [octal latch](guide:parts/octal_latch) that is open until one of its own outputs goes low. That shuts it, so nobody else gets in |
| Number | a [priority encoder](guide:parts/priority_encoder) turns the one line that is low into a number |
| Horn | a [dual timer](guide:parts/dual_timer): one half says how long, the other makes the beeps |
| Desk and digit | NEXT, and the number |

The latch closes a few millionths of a second after a key. Two players who press in the same twentieth of a second reach it together, though: then both lamps light, and the desk shows the higher number.
