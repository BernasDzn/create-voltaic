---
part: SLIDE_SWITCH
summary: A switch that sends COM one way or the other.
tags: toggle, changeover, spdt, select, hand
leads:
  1: Meets COM with the slider at this end.
  COM: The middle lead, the one that chooses.
  2: Meets COM with the slider at the other end.
---
The [toggle switch](guide:parts/switch) opens and closes one path. This one has two, and COM is always on one of them.

```demo
supply: 5
part: SL 2,2 up
part: R 4,1 down 330
part: R 5,1 down 330
part: E 4,3 down 1
part: E 5,3 down 3
trace: 5,3 5,2
trace: 4,1 3,1 3,2 2,2
trace: 5,4 4,4
trace: 3,4 4,4
trace: 5,1 5,0 2,0
trace: 4,3 4,2
trace: 1,0 1,1 2,1
pin: VCC 1,0
pin: GND 3,4
toggle: SL1.set | Slide it over
caption: Click the switch on the board, or use the button.
```

## Wiring it

- **To choose a source:** the two sources on 1 and 2, the load on COM.
- **For a clean logic level:** 1 on ground, 2 on VCC, and COM is always firmly one or the other. No pull-up needed.
- **To choose where power goes**, as here: supply on COM.

On a placed board, click it to slide it. It stays where you leave it.
