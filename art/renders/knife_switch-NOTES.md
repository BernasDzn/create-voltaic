# Knife switch: notes for code

Models
- Static base: `voltaic:block/knife_switch` (slate base, copper jaws and hinges, brass terminals). Facing NORTH.
- Partial: `voltaic:block/knife_switch/blade` (two copper blades, fibre crossbar, porcelain handle).
  It is modelled in the **closed** position, lying in the jaws.

Layout (pixels, block space 0..16, facing north)
- Jaws at the north end (z 1..5), hinges at the south end (z 11..15.5).
- Double pole: blades at x 4.5..5.5 and x 10.5..11.5.

Pivot
- Hinge pin axis: the **X axis** through **(8, 4.5, 13.5)** px, i.e. (0.5, 0.28125, 0.84375) in block units.
- Opening rotates the blade about that axis so its north (free) end lifts up. With the usual
  right-handed axes (x east, y up, z south; JOML/`Axis.XP`), that is a **positive** angle.
  Closed = 0°, open ≈ 75° (see `knife_switch-open-*.png`). Don't go past ~100° or the handle
  dips into the base on the south side.
- For other facings, rotate the whole thing (base and blade together) about the block centre
  by the facing first, then apply the blade rotation in model space, as Create does.

Verification
- `art/renders/*.png` come from `art/tools/switchgear/render.mjs`, a small three.js renderer that
  follows vanilla's model rules (per-face UV, face rotation, nearest filtering, cutout alpha,
  directional face shading).
- Every `.bbmodel` in this group was also loaded in Blockbench 5.2.2 (web) and re-exported to Java
  JSON; the export matched the committed JSON exactly (geometry, UVs, texture keys).
