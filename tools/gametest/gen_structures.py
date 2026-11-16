#!/usr/bin/env python3
"""Writes the GameTest structures (mod/src/main/resources/data/voltaic/structure/*.nbt).

Usage: python3 tools/gametest/gen_structures.py
"""
import os, sys

sys.path.insert(0, os.path.join(os.path.dirname(__file__), '..', 'ponder'))
import gen_structures as g  # noqa: E402

g.OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'mod', 'src', 'main', 'resources', 'data', 'voltaic', 'structure')
g.PLATE = 'minecraft:grass_block'
# a strip of field for radio links: stations along x, up to ~90 blocks apart
g.structure('radio_field', (100, 18, 9), {})
g.structure('bench', (9, 6, 9), {})
