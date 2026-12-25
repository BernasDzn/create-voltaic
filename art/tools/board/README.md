# Circuit boards

What a placed board looks like comes from four places:

| What | Where |
|---|---|
| Parts, chips, pins, screws, light (190 models, 5 textures) | `gen_board_parts.py` → `models/block/board`, `textures/block/board` |
| The bare plate and its mount | `gen_plate.py` → `models/block/circuit_board.json`, `textures/block/circuit_board/plate_*` |
| Covers and the block states | `../pcb/gen_covers.py` |
| Traces, pads, shadows and scorches, painted for each design as the game runs | `client/board/look/BoardSurface.java` |
| Which model stands where, and what moves or lights | `client/board/look/BoardScene.java` |
| Icons of boards on their way down the line | `gen_board_items.py` |

`pixels.py` has the palettes, a little canvas, skins (how a face of a material is painted) and `Part`, which packs the
faces of a model into its texture. Four texels to a model pixel (`T`).

A part's model has the part's own point (its first lead) at x 8, z 8 and the board's face at y 0. +x runs along the
part's direction, +z across it. Moving pieces have their pivot there instead.

## A new part
1. Draw it in `gen_board_parts.py` under the lower case name of its `Kind`, and run that from the repo root. A chip
   only needs a line in `CHIP`.
2. Add the name to `BoardScene.models()` (chips are there by themselves). If anything on it moves, lights or is glass, give
   it a case in `BoardScene.live()` and take it out of `BoardScene.isStill()`.
3. Run `python3 art/tools/defight.py` and `python3 art/tools/center_icons.py`, as after any change to models or icons.
4. Look at it with the preview below, then in the game.

## The preview
`BoardPreview.java` lays out `.pcb` files with the game's own classes and `preview.mjs` renders them, without the game:

    javac -d /tmp/board -cp gson.jar:joml.jar -sourcepath solver/src/main/java:mod/src/main/java art/tools/board/BoardPreview.java
    java -cp /tmp/board:gson.jar:joml.jar BoardPreview /tmp/scene.json docs/layouts/sensors/thermostat.pcb [--on] [--burnt] [--covered]
    THREE=.../three.module.js REF_ASSETS=<unpacked assets of Minecraft and Create> node art/tools/board/preview.mjs /tmp/scene.json out.png

`python3 art/tools/board/fights.py /tmp/scene.json` lists faces of such a scene that lie in one plane, or nearly, and would
flicker; run it with `--on`, and once more with `--on --covered`. BoardScene.places keeps parts that touch a hair apart.

## In the game
The bodies of the parts are quads of the block's own model (`client/render/board/BoardModel`), so the world's mesh holds
them and they are lit as any block is. `CircuitBoardRenderer` tells the mesh what to show once a board has come into view, and
draws the rest each frame: the painted face (`FaceAtlas` keeps the pictures of all designs in one texture), glass, light,
moving pieces and lettering. In the guide, in Ponder and on moving contraptions it draws the bodies too.
