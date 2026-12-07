"""Exports the owl renders as app resources.

Usage: Blender -b --factory-startup -P design/owl/export_android.py
"""
import os

import bpy
import numpy as np

here = os.path.dirname(os.path.abspath(__file__))
out = os.path.join(here, "..", "..", "app", "src", "main", "res", "drawable-nodpi")
os.makedirs(out, exist_ok=True)
for state in ("awake", "asleep"):
    image = bpy.data.images.load(os.path.join(here, f"dark-{state}.png"))
    image.scale(660, 660)  # 220 dp on an xxhdpi screen
    image.filepath_raw = os.path.abspath(os.path.join(out, f"owl_{state}.webp"))
    image.file_format = "WEBP"
    image.save(quality=90)

# Launcher icon foreground: the head centred on a larger transparent canvas, because
# launchers show only the middle two thirds of an adaptive icon.
source = bpy.data.images.load(os.path.join(here, "dark-awake.png"), check_existing=False)
pixels = np.empty(1024 * 1024 * 4, dtype=np.float32)
source.pixels.foreach_get(pixels)
canvas = np.zeros((1320, 1320, 4), dtype=np.float32)
canvas[46:46 + 1024, 148:148 + 1024] = pixels.reshape(1024, 1024, 4)  # rows run bottom-up
icon = bpy.data.images.new("icon", 1320, 1320, alpha=True)
icon.pixels.foreach_set(canvas.ravel())
icon.scale(432, 432)  # 108 dp on an xxxhdpi screen
icon.filepath_raw = os.path.abspath(os.path.join(out, "owl_icon.webp"))
icon.file_format = "WEBP"
icon.save(quality=90)
