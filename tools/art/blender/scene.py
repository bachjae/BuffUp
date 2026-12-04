"""Renders a battle backdrop: CC0 props scattered on a ground plane, seen from where the fight is,
with distance haze baked into the materials. The sky is left transparent for compose.py.
usage: scene.py -- job.json
job: {out, name, w, h, samples, seed, ground:[r,g,b], fog:[r,g,b], fog_dist, ambient:[r,g,b], ambient_k,
      sun:{dir:[x,y,z], color, k}, cam:{loc, look, lens}, lights:[{loc, color, k, r}], groups:[{files, n, x, y, s, rz}],
      place:[{file, loc, rz, s}], emissive:{material-name-part: strength}}"""
import bpy, sys, math, json, os, random
from mathutils import Vector
from bpy_extras.object_utils import world_to_camera_view
J = json.load(open(sys.argv[sys.argv.index('--') + 1]))
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
sc.render.engine = 'CYCLES'; sc.cycles.device = 'CPU'; sc.cycles.samples = J.get('samples', 64)
sc.cycles.use_denoising = True; sc.render.film_transparent = True
sc.render.resolution_x, sc.render.resolution_y = J.get('w', 1200), J.get('h', 720)
sc.view_settings.view_transform = 'Standard'; sc.view_settings.exposure = J.get('exposure', 0.0)
sc.cycles.max_bounces = 4
w = bpy.data.worlds.new("w"); sc.world = w; w.use_nodes = True
bg = w.node_tree.nodes["Background"]; bg.inputs[0].default_value = (*J.get('ambient', (0.7, 0.8, 1.0)), 1)
bg.inputs[1].default_value = J.get('ambient_k', 0.6)
rnd = random.Random(J.get('seed', 1))
cache = {}


def add(path, loc, rz, s, glow=0, tint=None, tilt=(0, 0)):
    """Imports a model once, then links copies of its meshes."""
    if path not in cache:
        before = set(bpy.data.objects)
        bpy.ops.import_scene.gltf(filepath=path)
        new = [o for o in set(bpy.data.objects) - before]
        for o in new:
            if o.type != 'MESH': continue
            o.data.transform(o.matrix_world); o.matrix_world.identity(); o.parent = None
        for o in new:
            if o.type != 'MESH': bpy.data.objects.remove(o)
        new = [o for o in set(bpy.data.objects) - before]
        for o in new: o.hide_render = True; o.hide_viewport = True
        cache[path] = new
    out = []
    for src in cache[path]:
        o = src.copy(); sc.collection.objects.link(o); o.hide_render = False; o.hide_viewport = False
        o.location = loc; o.rotation_euler = (math.radians(tilt[0]), math.radians(tilt[1]), math.radians(rz)); o.scale = (s, s, s); out.append(o)
        if glow: o['glow'] = glow
        if tint: o['tint'] = list(tint)
    return out


placed = []
for g in J.get('groups', []):
    tries = 0; n = 0
    while n < g['n'] and tries < g['n'] * 40:
        tries += 1
        x = rnd.uniform(*g['x']); y = rnd.uniform(*g['y'])
        clear = g.get('clear', J.get('clear', [3.2, -6]))  # keep |x| > clear[0] for y > clear[1]
        if abs(x) < clear[0] and y > clear[1]: continue
        gap = g.get('gap', 0)
        if gap and any((Vector((x, y)) - p).length < gap for p in placed): continue
        placed.append(Vector((x, y)))
        add(rnd.choice(g['files']), (x, y, g.get('z', 0)), rnd.uniform(*g.get('rz', [0, 360])), rnd.uniform(*g.get('s', [1, 1])), g.get('glow', 0), rnd.choice(g['tints']) if g.get('tints') else None)
        n += 1
for p in J.get('place', []):
    add(p['file'], tuple(p['loc']), p.get('rz', 0), p.get('s', 1), p.get('glow', 0), p.get('tint'), p.get('tilt', (0, 0)))

bpy.ops.mesh.primitive_plane_add(size=400, location=(0, -150, 0)); ground = bpy.context.object
gm = bpy.data.materials.new("Ground"); gm.use_nodes = True; ground.data.materials.append(gm)

cam_d = J['cam']
bpy.ops.object.camera_add(location=cam_d['loc']); cam = bpy.context.object
cam.rotation_euler = (Vector(cam_d['look']) - Vector(cam_d['loc'])).to_track_quat('-Z', 'Y').to_euler()
cam.data.lens = cam_d.get('lens', 30); cam.data.clip_end = 600; sc.camera = cam
cpos = Vector(cam_d['loc'])

# Materials: ground colour, a matte finish, and glow for named materials (lava, crystals, windows).
emis = J.get('emissive', {})
for o in [o for o in sc.objects if o.type == 'MESH' and not o.hide_render]:
    for i, m in enumerate(o.data.materials):
        if m is None: continue
        p = m.node_tree.nodes.get("Principled BSDF")
        if not p: continue
        if o is ground:
            p.inputs["Roughness"].default_value = 0.95
            nt = m.node_tree; tc = nt.nodes.new('ShaderNodeTexCoord'); nz = nt.nodes.new('ShaderNodeTexNoise')
            nz.inputs['Scale'].default_value = J.get('ground_scale', 0.08); nz.inputs['Detail'].default_value = 6
            ramp = nt.nodes.new('ShaderNodeValToRGB'); g1 = J.get('ground', (0.3, 0.5, 0.25)); g2 = J.get('ground2', g1)
            ramp.color_ramp.elements[0].position = 0.35; ramp.color_ramp.elements[0].color = (*g1, 1)
            ramp.color_ramp.elements[1].position = 0.65; ramp.color_ramp.elements[1].color = (*g2, 1)
            nt.links.new(tc.outputs['Object'], nz.inputs['Vector']); nt.links.new(nz.outputs['Fac'], ramp.inputs['Fac'])
            nt.links.new(ramp.outputs['Color'], p.inputs['Base Color'])
            continue
        p.inputs["Roughness"].default_value = max(0.6, p.inputs["Roughness"].default_value); p.inputs["Specular IOR Level"].default_value = 0.25
        if o.get('glow'):
            tint = tuple(o['tint']) if o.get('tint') else None
            key = m.name + '_g' + ('' if tint is None else '_%.2f_%.2f_%.2f' % tint)
            if key not in bpy.data.materials:
                gmat = m.copy(); gmat.name = key; gp = gmat.node_tree.nodes.get("Principled BSDF")
                if tint is not None:
                    for l in list(gmat.node_tree.links):
                        if l.to_socket == gp.inputs["Base Color"]: gmat.node_tree.links.remove(l)
                    gp.inputs["Base Color"].default_value = (*tint, 1)
                gp.inputs["Emission Color"].default_value = gp.inputs["Base Color"].default_value; gp.inputs["Emission Strength"].default_value = o['glow']
            o.material_slots[i].link = 'OBJECT'; o.material_slots[i].material = bpy.data.materials[key]
            continue
        for key, k in emis.items():
            if key.lower() in m.name.lower():
                p.inputs["Emission Color"].default_value = p.inputs["Base Color"].default_value; p.inputs["Emission Strength"].default_value = k

sun = J.get('sun', {})
bpy.ops.object.light_add(type='SUN'); L = bpy.context.object
L.data.energy = sun.get('k', 3.0); L.data.color = sun.get('color', (1, 0.95, 0.85)); L.data.angle = math.radians(sun.get('soft', 8))
L.rotation_euler = (-Vector(sun.get('dir', (-0.5, 0.6, -0.6)))).to_track_quat('Z', 'Y').to_euler()
for l in J.get('lights', []):
    bpy.ops.object.light_add(type='POINT', location=l['loc']); P = bpy.context.object
    P.data.energy = l.get('k', 300); P.data.color = l.get('color', (1, 0.6, 0.3)); P.data.shadow_soft_size = l.get('r', 0.3)

foot = world_to_camera_view(sc, cam, Vector((0, 0, 0)))
os.makedirs(J['out'], exist_ok=True)
json.dump({'ground': 1 - foot.y, 'horizon': 1 - world_to_camera_view(sc, cam, cpos + Vector((0, -1000, 0))).y},
          open(os.path.join(J['out'], J['name'] + '.meta.json'), 'w'))
print("GROUNDLINE", 1 - foot.y)
sc.render.filepath = os.path.join(J['out'], J['name'] + '.png')
bpy.ops.render.render(write_still=True)
# Depth pass for haze: distance from the camera / 400, written linearly to a 16-bit PNG.
dm = bpy.data.materials.new("Depth"); dm.use_nodes = True; nt = dm.node_tree; nt.nodes.clear()
cd = nt.nodes.new('ShaderNodeCameraData'); mt = nt.nodes.new('ShaderNodeMath'); mt.operation = 'DIVIDE'; mt.inputs[1].default_value = 400
em = nt.nodes.new('ShaderNodeEmission'); out = nt.nodes.new('ShaderNodeOutputMaterial')
nt.links.new(cd.outputs['View Distance'], mt.inputs[0]); nt.links.new(mt.outputs[0], em.inputs['Strength'])
nt.links.new(em.outputs[0], out.inputs['Surface'])
bpy.context.view_layer.material_override = dm
for o in sc.objects:
    if o.type == 'LIGHT': o.hide_render = True
sc.world.node_tree.nodes["Background"].inputs[1].default_value = 0
sc.cycles.samples = 8; sc.cycles.use_denoising = False; sc.view_settings.view_transform = 'Raw'
sc.render.image_settings.color_mode = 'BW'; sc.render.image_settings.color_depth = '16'; sc.render.filter_size = 0.5
sc.render.filepath = os.path.join(J['out'], J['name'] + '.depth.png')
bpy.ops.render.render(write_still=True)
print("DONE")
