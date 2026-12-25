# Art tools

- `kit/`: paints and builds **every machine model**: models, partials, item models and textures. See `kit/README.md`.
- `defight.py`: run it last, after any generator. It moves overlapping faces in one plane 0.03 px apart, so
  they don't shimmer in game; `--check` only lists the models that need it.
- `center_icons.py`: run it last too, after `defight.py`. It draws every item in its inventory slot the way the
  game does and moves it to the middle (`display.gui` of a 3D item, whole pixels of a sprite), and shrinks an icon
  that would spill over the slot. `--check` only lists the ones that are off, `--sheet icons.png` draws them all.
  Needs numpy and Pillow.
- `board/`: the placed circuit boards, the parts on them and the icons of boards. See its README.
- `pcb/`: the covers of placed boards, the icons of parts, the fluids.
- `create_style/`: item icons (tools, tapes, bulbs) and the palette and edge painter they share. See its README.
- `gen_instruments.py`: colours and paths the scripts in `pcb/` share.
- `gui/`: the guide's and the creative menu's sprites, and with `gen_panels.py` those of the block menus and the multimeter (section 8 of the style guide). `branding/`: logo, banner and promo pictures; it also renders any model.

The scripts that built the machine models before 2026-12-25, their Blockbench sources and pictures are in the git history.
