# Logo, banner and icon

Everything is original: the letters are pixel maps in `letters.txt`, and the machines and parts are the mod's own models and item sprites.

| File | For |
|---|---|
| `docs/branding/banner.png` (2400 x 800, transparent) | README, project pages |
| `docs/branding/logo.png` (2000 wide, transparent) | anywhere the name stands alone |
| `docs/branding/icon.png` (512 x 512) | project icon on Modrinth and CurseForge |
| `docs/readme/{power,wiring,machines,instruments,radio}.png` (240 x 240, transparent) | the tour in the README |
| `docs/readme/boards.png` (the same size) | the same tour; `docs/layouts/sensors/thermostat.pcb` in the preview of `art/tools/board/`, cut out, with the ink of `compose.py` |
| `mod/src/main/resources/voltaic_icon.png` (the icon) | mod lists, in game and in launchers, which show it in a small square |

To make them again (needs `three`, Playwright, and the unpacked `assets/` of the Create and Minecraft client jars):

    export THREE=.../three/build/three.module.js CREATE_ASSETS=.../create/assets MC_ASSETS=.../minecraft/assets
    cd art/tools/branding
    node render_words.mjs words.json /tmp/words 3000 1600
    node render_props.mjs props.json /tmp/props 1000
    python3 compose.py /tmp/words /tmp/props /tmp/out

- Text, colours and tilt of each line: `words.json`. The tagline is the line called `tagline`.
- Which machines are shown and how they are turned: `props.json` (the README's are called `readme_...`). After a machine's model changes, make the pictures again. Where they stand: `LEFT` and `RIGHT` in `compose.py`.
- There is no Minecraft wordmark on purpose: Mojang's usage guidelines don't allow its brand as part of another project's logo.
