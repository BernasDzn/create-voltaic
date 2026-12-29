---
title: Television studio
group: show
order: 9
icon: television_camera
summary: A stage, a camera and a transmitter with its mast, and a cottage where somebody watches.
tags: television, tv, studio, camera, set, station, broadcast, cottage, watch
see: radio/television_camera, radio/television_transmitter, radio/television_set, radio/television_aerial
---
```machine
file: studio
room: 3, 1, 2, 10, 8
```

1. The lever beside the door down. The red lamp lights, and the monitor in the wall warms up and shows the stage.
2. **Right-click** the camera to point it the way you look. Hold and drag for its lens.
3. It is on the air, on channel 1.

Put a disc in the jukebox, stand behind the desk, and somebody has to watch:

```machine
file: television
room: 1, 1, 2, 7, 6
```

Place the cottage anywhere, up to some ten thousand blocks away. The set is on and tuned to channel 1, with snow until the studio sends. Its aerial points to the north and so does the studio's. If the picture has snow in it, turn them towards each other with a [Wrench](item:create:wrench).

- **Alone?** Let the camera look at the stage, and go home. Or put a [Create](guide:create/index) train past the window. For a studio far away, `/forceload add` the chunks it stands in.
- **A second station.** Print another studio, and turn its transmitter to channel 2.

Both run on 120 volts at 60 Hz from a creative source: in the studio behind the wall with the monitor in it, in the cottage inside the chimney. In survival an [Alternator](item:voltaic:alternator) gives it. The studio draws 190 W, the cottage 90 W.
