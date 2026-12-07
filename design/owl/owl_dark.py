"""PeekOwl "night guard" owl: dark metal plumage, glowing eyes.

Usage: Blender -b --factory-startup -P owl_dark.py -- <awake|asleep> <out.png> [size] [samples]
"""
import math
import os
import random
import sys

import bpy
import numpy as np
from mathutils import Vector, noise

args = sys.argv[sys.argv.index("--") + 1:]
STATE, OUT = args[0], args[1]
SIZE = int(args[2]) if len(args) > 2 else 1024
SAMPLES = int(args[3]) if len(args) > 3 else 128
AWAKE = STATE == "awake"
random.seed(11)

# reuse the geometry helpers of the natural owl without running its scene
source = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "owl.py")).read()
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene


def take(start, end):
    exec(source[source.index(start):source.index(end)], globals())


take("def lin(", "CREAM, BUFF")
take("HEAD = (", "FEATHER = material")
take("def mesh_object(", "def mix(")
take("def mix(", "def plumage(")
take("def inside(", "def cover(")
take("def cap(", "def iris_color(")

EYE_R = 0.23


def metal(name, color=None, rough=0.34, metallic=0.85, attribute=None):
    m = material(name, color, rough, 0.0, attribute)
    m.node_tree.nodes["Principled BSDF"].inputs["Metallic"].default_value = metallic
    return m


def glow(name, color, strength):
    m = material(name, color * 0.4, 0.2)
    bsdf = m.node_tree.nodes["Principled BSDF"]
    bsdf.inputs["Emission Color"].default_value = (*color, 1)
    bsdf.inputs["Emission Strength"].default_value = strength
    return m


FEATHER = metal("plates", rough=0.36, metallic=0.75, attribute="col")
STEEL = metal("steel", lin("4A5468"), 0.28)
DARKSTEEL = metal("dark steel", lin("232B3B"), 0.3)
CYAN = glow("cyan", lin("38D6FF"), 2.2 if AWAKE else 0.5)
BLUE = glow("blue", lin("1466FF"), 2.0 if AWAKE else 0.4)
PLATES = [lin(c) for c in ("222A3A", "2E384C", "3B465C", "181E2C", "56627A")]


def surface(x, z):
    """Front-most Y of the owl at (x, z)."""
    best = 0.0
    for c, r in (HEAD, BODY):
        k = 1 - (x / r.x) ** 2 - ((z - c.z) / r.z) ** 2
        if k > 0:
            best = min(best, c.y - r.y * math.sqrt(k))
    return best


def skin(ellipsoid, dent):
    c, r = ellipsoid
    seg, rings = 96, 64
    verts, faces = [], []
    for j in range(rings + 1):
        th = math.pi * j / rings
        for i in range(seg):
            ph = 2 * math.pi * i / seg
            p = c + Vector((r.x * math.sin(th) * math.cos(ph), r.y * math.sin(th) * math.sin(ph), r.z * math.cos(th)))
            d = p - c
            n = Vector((d.x / r.x ** 2, d.y / r.y ** 2, d.z / r.z ** 2)).normalized()
            verts.append(p + n * ((dimple(p) if dent else 0) - 0.04))
    for j in range(rings):
        for i in range(seg):
            a, b = j * seg + i, j * seg + (i + 1) % seg
            faces.append((a, a + seg, b + seg, b))
    mesh_object("skin", verts, faces, DARKSTEEL)


plates, lights = Feathers(), Feathers()


def cover(ellipsoid, other, count):
    c, r = ellipsoid
    golden = math.pi * (3 - math.sqrt(5))
    for i in range(count):
        z = 1 - 2 * (i + 0.5) / count
        rad = math.sqrt(1 - z * z)
        unit = Vector((math.cos(golden * i) * rad, math.sin(golden * i) * rad, z))
        p = c + Vector((unit.x * r.x, unit.y * r.y, unit.z * r.z))
        if p.z < -2.4 or inside(p, other):
            continue
        n = Vector((unit.x / r.x, unit.y / r.y, unit.z / r.z)).normalized()
        face = p.y < -0.25 and p.z > -0.68
        side = -1 if p.x < 0 else 1
        dx, dz = p.x - side * EYE_X, p.z - EYE_Z
        d = math.hypot(dx, dz)
        if face and d < EYE_R:
            continue
        p = p + n * (dimple(p) if ellipsoid is HEAD else 0)
        color = random.choice(PLATES).copy()
        if face and abs(p.x) < 0.34 and p.z < 0.0:
            color = color * 0.35
        if face and d < 0.52:
            plates.add(p, n, Vector((dx, 0, dz)), 0.17, 0.045, color, lift=0.16)
        elif ellipsoid is HEAD and p.z > 0.5:
            plates.add(p, n, Vector((noise.noise(p * 7), 0.4, 0.8)), 0.12, 0.07, color * 1.5, lift=0.55)
        elif ellipsoid is BODY:
            flow = Vector((p.x * 0.5, 0.15, -1))
            plates.add(p, n, flow, 0.27, 0.17, color, lift=0.24)
            if abs(p.x) > 0.8 and p.y < 0 and random.random() < 0.09:
                lights.add(p + n * 0.05, n, flow, 0.24, 0.045, lin("38D6FF"), lift=0.28)
        else:
            plates.add(p, n, Vector((p.x * 0.9, 0.25, -0.7)), 0.24, 0.08, color, lift=0.24)


skin(HEAD, True)
skin(BODY, False)
cover(HEAD, BODY, 3600)
cover(BODY, HEAD, 1300)
plates.build("plumage")
light_ob = lights.build("edge lights")
light_ob.data.materials[0] = CYAN


def sweep(points, width, mat, depth=0.35, name="blade"):
    n = len(points) - 1
    radii = [width * math.sin(math.pi * (0.12 + 0.88 * i / n)) ** 0.8 + 0.003 for i in range(n + 1)]
    tube(points, radii, mat, name, squash=depth, seg=6)


def on_face(x, z, out):
    return Vector((x, surface(x, z) - out, z))


for s in (-1, 1):
    # ear blades fanning out, each ending in a glowing tip
    for k in range(4):
        start = on_face(s * (0.12 + 0.2 * k), 0.4 + 0.015 * k, 0.07)
        end = Vector((s * (0.82 + 0.17 * k), -0.42 + 0.06 * k, 1.38 - 0.17 * k))
        mid1 = start.lerp(end, 0.35) + Vector((0, -0.28, -0.04))
        mid2 = start.lerp(end, 0.72) + Vector((-s * 0.1, -0.12, -0.04))
        path = bezier(start, mid1, mid2, end, 32)
        sweep(path, 0.085 - 0.006 * k, STEEL if k % 2 == 0 else DARKSTEEL)
        tip = [p + Vector((0, -0.016, 0)) for p in path[22:]]
        tube(tip, [0.036 * (1 - i / (len(tip) - 1)) + 0.002 for i in range(len(tip))], CYAN, "tip", squash=0.6, seg=8)
        line = [p + Vector((0, -0.045, 0)) for p in path[8:20]]
        tube(line, [0.006] * len(line), CYAN, "etch", seg=6)
    # heavy angled brow that gives the stare
    for k, (mat, w) in enumerate(((STEEL, 0.095), (DARKSTEEL, 0.06))):
        a = on_face(s * 0.02, -0.0 + 0.14 * k, 0.17 - 0.03 * k)
        b = on_face(s * 0.3, 0.2 + 0.13 * k, 0.24 - 0.03 * k)
        c = on_face(s * 0.62, 0.34 + 0.12 * k, 0.17)
        d = Vector((s * 1.04, -0.42, 0.52 + 0.14 * k))
        sweep(bezier(a, b, c, d, 32), w, mat, 0.45, "brow")

# chevron plates on the forehead
for k in range(5):
    spread = 0.07 + 0.055 * k
    z = 0.2 + 0.12 * k
    for s in (-1, 1):
        a = on_face(0.0, z, 0.1 - 0.008 * k)
        d = on_face(s * spread * 1.7, z + 0.3, 0.06)
        sweep(bezier(a, a.lerp(d, 0.33), a.lerp(d, 0.66), d, 16), 0.042, STEEL if k % 2 == 0 else DARKSTEEL, 0.4)


def loop(center, radius, thickness, mat, start=0.0, end=2 * math.pi, wave=0.0, turns=0, phase=0.0,
         tilt=0.0, name="ring"):
    """Torus arc facing the camera; wave/turns braid it like knotwork."""
    seg, sides = 220, 10
    verts, faces = [], []
    for i in range(seg + 1):
        a = start + (end - start) * i / seg
        r = radius + wave * math.sin(turns * a + phase)
        radial = Vector((math.cos(a), 0, math.sin(a)))
        p = center + radial * r + Vector((0, wave * 0.55 * math.cos(turns * a + phase), 0))
        p.y += tilt * math.cos(a) * radius
        for j in range(sides):
            b = 2 * math.pi * j / sides
            verts.append(p + radial * (math.cos(b) * thickness) + Vector((0, math.sin(b) * thickness, 0)))
    for i in range(seg):
        for j in range(sides):
            x, y = i * sides + j, i * sides + (j + 1) % sides
            faces.append((x, y, y + sides, x + sides))
    mesh_object(name, verts, faces, mat)


def eye_color(k, ph):
    streak = noise.noise(Vector((math.cos(ph) * 12, math.sin(ph) * 12, k * 2)))
    color = mix(lin("4FC4FF"), lin("0A5CF0"), (k - 0.3) / 0.3)
    color = mix(color, lin("03158A"), (k - 0.62) / 0.28)
    return color * (1 + streak * 0.7)


iris_mat = material("iris", rough=0.05, coat=1.0, attribute="col")
nodes = iris_mat.node_tree.nodes
attr = next(n for n in nodes if n.type == "ATTRIBUTE")
iris_mat.node_tree.links.new(attr.outputs["Color"], nodes["Principled BSDF"].inputs["Emission Color"])
nodes["Principled BSDF"].inputs["Emission Strength"].default_value = 0.95
black = material("pupil", lin("010204"), 0.02, coat=1.0)

for s in (-1, 1):
    x = s * EYE_X
    center = Vector((x, front_y(x, EYE_Z) + 0.17, EYE_Z))
    front = Vector((x, front_y(x, EYE_Z) - 0.06, EYE_Z))
    if AWAKE:
        cap(center, EYE_R, 1.45, iris_mat, eye_color, "iris")
        cap(center, EYE_R + 0.004, 0.4, black, name="pupil")
    else:
        cap(center, EYE_R, 1.5, DARKSTEEL, name="shutter")
        for dz in (0.07, -0.005, -0.08):
            pts = []
            for i in range(33):
                u = -1 + i / 16
                px, pz = u * EYE_R * 0.93, dz - 0.055 * (1 - u * u)
                pts.append(center + Vector((px, -math.sqrt(max((EYE_R + 0.012) ** 2 - px * px - pz * pz, 0)), pz)))
            tube(pts, [0.008] * len(pts), CYAN if dz == -0.005 else STEEL, "slat", seg=8)
    loop(front, EYE_R + 0.02, 0.032, STEEL, tilt=0)
    loop(front + Vector((0, -0.02, 0)), EYE_R + 0.055, 0.008, BLUE)
    loop(front + Vector((0, 0.01, 0)), EYE_R + 0.09, 0.022, DARKSTEEL)
    # braided band and outer armour ring with light strips
    arc = (math.radians(100), math.radians(260)) if s < 0 else (math.radians(-80), math.radians(80))
    for phase in (0, math.pi * 2 / 3, math.pi * 4 / 3):
        loop(front + Vector((0, 0.0, 0)), EYE_R + 0.18, 0.016, STEEL, *arc, wave=0.04, turns=18, phase=phase,
             tilt=0.0, name="braid")
    loop(front + Vector((0, 0.02, 0)), EYE_R + 0.27, 0.035, DARKSTEEL, *arc)
    loop(front + Vector((0, -0.025, 0)), EYE_R + 0.31, 0.009, CYAN, arc[0] + 0.12, arc[1] - 0.12)

# long faceted hooked beak: two bright blades around a dark groove
blade_mat = metal("beak blade", lin("7FA6D8"), 0.24, 0.8)
blade_bsdf = blade_mat.node_tree.nodes["Principled BSDF"]
blade_bsdf.inputs["Emission Color"].default_value = (*lin("1B5FBF"), 1)
blade_bsdf.inputs["Emission Strength"].default_value = 0.22 if AWAKE else 0.1
groove_mat = metal("beak groove", lin("1A2740"), 0.2)
silver = metal("beak silver", lin("D5DEEC"), 0.26, 0.9)

base = front_y(0, -0.12)
spine = bezier(Vector((0, base - 0.08, 0.07)), Vector((0, base - 0.58, 0.01)),
               Vector((0, base - 0.52, -0.42)), Vector((0, base - 0.2, -0.8)), 32)


def half_width(i):
    if i < 9:  # rounded root
        return 0.05 + 0.12 * math.sin(math.pi / 2 * i / 9)
    return 0.17 * (1 - ((i - 9) / 23) ** 1.35) + 0.004


# cross-section (across, forward) in half-widths, counter-clockwise from the left edge
SECTION = [(-1.0, 0.0), (-0.8, 0.58), (-0.4, 0.9), (0.0, 0.72), (0.4, 0.9), (0.8, 0.58), (1.0, 0.0), (0.0, -0.7)]
N = len(SECTION)
verts, faces, which = [], [], []
for i, p in enumerate(spine):
    w = half_width(i)
    verts += [p + Vector((x * w, -y * w, 0)) for x, y in SECTION]
for i in range(32):
    for j in range(N):
        x, y = i * N + j, i * N + (j + 1) % N
        faces.append((x, y, y + N, x + N))
        # silver hook at the root, bright blades below it, dark centre and edges
        if i < 10 and j in (1, 2, 3, 4):
            which.append(2)
        else:
            which.append(0 if j in (1, 4) else 1)
faces.append(tuple(range(N))[::-1])
which.append(2)
beak = mesh_object("beak", verts, faces, blade_mat, smooth=False)
beak.data.materials.append(groove_mat)
beak.data.materials.append(silver)
for poly, index in zip(beak.data.polygons, which):
    poly.material_index = index
    poly.use_smooth = True
for edge in beak.data.edges:  # smooth along the beak, crisp ridges between the facets
    first, second = sorted(edge.vertices)
    edge.use_edge_sharp = second - first == N

# thin light catching both ridges and the hooked tip
for s in (-1, 1):
    ridge = [spine[i] + Vector((s * 0.4 * half_width(i), -0.9 * half_width(i) - 0.004, 0)) for i in range(11, 33)]
    tube(ridge, [0.006 * (1 - 0.6 * k / 21) for k in range(22)], CYAN, "beak light", seg=6)

# collar chevrons
for k in range(3):
    for s in (-1, 1):
        a = on_face(0, -0.98 - 0.12 * k, 0.1)
        d = on_face(s * 0.86, -0.55 - 0.1 * k, 0.08)
        sweep(bezier(a, on_face(s * 0.25, -0.9 - 0.12 * k, 0.14), on_face(s * 0.58, -0.7 - 0.12 * k, 0.14), d, 24),
              0.05, STEEL if k == 0 else DARKSTEEL, 0.4, "collar")

# chest emblem: a keyhole inside a hexagon
ey = surface(0, -1.55) - 0.14
mid = Vector((0, ey, -1.55))
hexagon = [mid + Vector((0.29 * math.sin(i * math.pi / 3), 0, 0.29 * math.cos(i * math.pi / 3))) for i in range(7)]
for a, b in zip(hexagon, hexagon[1:]):
    tube([a, a.lerp(b, 0.5), b], [0.022] * 3, CYAN, "hex", seg=8) if abs(a.x - b.x) > 0.01 else \
        mesh_object("hex side", [a + Vector((-0.022, 0, 0)), a + Vector((0.022, 0, 0)),
                                 b + Vector((0.022, 0, 0)), b + Vector((-0.022, 0, 0))], [(0, 1, 2, 3)], CYAN)
hole = [(0.075 * math.cos(a), 0.05 + 0.075 * math.sin(a))
        for a in [math.radians(-60 + 300 * i / 40) for i in range(41)]]
hole += [(-0.07, -0.13), (0.07, -0.13)]
mesh_object("keyhole", [mid + Vector((px, -0.01, pz)) for px, pz in hole], [tuple(range(len(hole)))], CYAN,
            smooth=False)

target = Vector((0, 0, -0.18))
cam_data = bpy.data.cameras.new("cam")
cam_data.lens = 105
cam = bpy.data.objects.new("cam", cam_data)
cam.location = (0, -10.6, -0.1)
cam.rotation_euler = (target - cam.location).to_track_quat("-Z", "Y").to_euler()
scene.collection.objects.link(cam)
scene.camera = cam


def area(location, energy, size, color):
    light = bpy.data.lights.new("a", "AREA")
    light.energy, light.size, light.color = energy, size, color
    ob = bpy.data.objects.new("a", light)
    ob.location = location
    ob.rotation_euler = (target - ob.location).to_track_quat("-Z", "Y").to_euler()
    scene.collection.objects.link(ob)


area((-1.2, -3.8, 3.6), 380, 1.4, (0.75, 0.85, 1.0))
area((3.8, -3.4, -0.4), 120, 3.0, (0.35, 0.5, 1.0))
area((3.0, 1.4, 1.4), 520, 1.0, (0.1, 0.45, 1.0))
area((-3.0, 1.4, 0.4), 520, 1.0, (0.1, 0.75, 1.0))

world = bpy.data.worlds.new("w")
world.use_nodes = True
bg = world.node_tree.nodes["Background"]
bg.inputs["Color"].default_value = (0.012, 0.02, 0.045, 1)
scene.world = world

scene.render.engine = "CYCLES"
scene.cycles.samples = SAMPLES
scene.cycles.use_denoising = True
prefs = bpy.context.preferences.addons["cycles"].preferences
prefs.compute_device_type = "METAL"
prefs.get_devices()
for device in prefs.devices:
    device.use = True
scene.cycles.device = "GPU"
scene.render.resolution_x = scene.render.resolution_y = SIZE
scene.render.film_transparent = True
scene.render.image_settings.file_format = "PNG"
scene.render.image_settings.color_mode = "RGBA"
scene.view_settings.view_transform = "Standard"
scene.render.filepath = OUT
bpy.ops.render.render(write_still=True)


# --- bloom around everything that glows --------------------------------------
def blur(a, radius):
    for axis in (0, 1):
        for _ in range(3):
            pad = [(0, 0)] * a.ndim
            pad[axis] = (radius + 1, radius)
            c = np.cumsum(np.pad(a, pad), axis=axis)
            hi = np.take(c, range(2 * radius + 1, c.shape[axis]), axis=axis)
            lo = np.take(c, range(0, c.shape[axis] - 2 * radius - 1), axis=axis)
            a = (hi - lo) / (2 * radius + 1)
    return a


img = bpy.data.images.load(OUT)
px = np.empty(SIZE * SIZE * 4, dtype=np.float32)
img.pixels.foreach_get(px)
px = px.reshape(SIZE, SIZE, 4)
alpha = px[..., 3:4]
rgb = px[..., :3] * alpha
mask = np.clip((rgb[..., 2:3] - rgb[..., 0:1] - 0.3) * 2.5, 0, 1) * np.clip((rgb[..., 2:3] - 0.55) * 3, 0, 1)
lit = rgb * mask
halo = np.clip(blur(lit, max(SIZE // 170, 1)) * 0.8 + blur(lit, max(SIZE // 40, 1)) * 1.1, 0, 1)
out_rgb = rgb + halo * (1 - rgb)
out_a = alpha + halo.max(axis=2, keepdims=True) * (1 - alpha)
px = np.concatenate([out_rgb / np.maximum(out_a, 1e-5), out_a], axis=2).clip(0, 1).astype(np.float32)
px[px[..., 3] < 2 / 255] = 0
img.pixels.foreach_set(px.ravel())
img.filepath_raw = OUT
img.file_format = "PNG"
img.save()
# flattened copy on the app background, for previews
back = np.array([int("070B16"[i:i + 2], 16) / 255 for i in (0, 2, 4)], dtype=np.float32)
flat = np.ones((SIZE, SIZE, 4), dtype=np.float32)
flat[..., :3] = px[..., :3] * px[..., 3:4] + back * (1 - px[..., 3:4])
preview = bpy.data.images.new("preview", SIZE, SIZE, alpha=True)
preview.pixels.foreach_set(flat.ravel())
preview.filepath_raw = OUT.replace(".png", "-preview.png")
preview.file_format = "PNG"
preview.save()
print("Bloom saved")
