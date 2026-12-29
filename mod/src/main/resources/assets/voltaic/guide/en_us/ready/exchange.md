---
title: Telephone exchange
group: door
order: 7
icon: telephone
summary: Eight lines, two phone booths, and the relays and shafts that find the number behind the front.
tags: telephone, phone, exchange, booth, call, switchboard, dial, strowger, voice, talk
see: radio/telephone, radio/line_selector, ready/intercom
---
```machine
file: exchange
```

1. The lever down, and the lamp lights.
2. Go into the left booth. **Right-click** the telephone to lift it, and wait for the tone.
3. Dial **14**: aim at the 1, right-click, then the 4. The bell rings in the right booth, and it stops when somebody lifts that one. With [Simple Voice Chat](guide:parts/microphone#your-own-voice) you hear each other.
4. Right-click beside the dial to hang up.

| Number | Telephone |
|---|---|
| 11 | the left booth |
| 14 | the right booth |
| 18 | on the wall of the exchange |
| 12, 13, 15, 16, 17 | free |

Alone, you can still try it: in the booth, **sneak and right-click** lays the handset aside. Dial, and go and watch the front. The shaft of number 11 climbs and turns, and the lamps of both lines light. Then answer in the other booth, or at the wall if you dialled 18.

## More telephones

On the roof stand two insulators for each line, over its selector: the front four pairs belong to the upper row, 11 to 14, those behind them to the lower one, 15 to 18. Run two wires from a free pair to a [telephone](guide:radio/telephone), or to one more booth:

```machine
file: phonebooth
```

It may stand thousands of blocks away. A wire goes on over [Wire Connectors](item:voltaic:wire_connector), up to 24 blocks from one to the next, and nobody has to be anywhere near the exchange while two others talk.

For more than eight, put more [selectors](guide:radio/line_selector) beside or on top of these.

## Inside

There is no board in it. The [line selectors](guide:radio/line_selector) do it all with relays, on 48 volts: a creative source here, four [Lead-Acid Batteries](item:voltaic:lead_acid_battery) in series in survival.
