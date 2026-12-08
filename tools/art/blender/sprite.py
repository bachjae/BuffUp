"""Renders a rigged glTF as game sprites with one fixed camera across every frame, so animations don't jitter.
usage: sprite.py -- job.json
job: {model, out, res, samples, yaw, pitch, show:[mesh names] | hide:[...], frames:[[action, frac], ...], view, pad}"""
import bpy, sys, math, json, os
from mathutils import Vector
J = json.load(open(sys.argv[sys.argv.index('--') + 1]))
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
sc.render.engine = 'CYCLES'; sc.cycles.device = 'CPU'; sc.cycles.samples = J.get('samples', 48)
sc.cycles.use_denoising = True; sc.render.film_transparent = True
sc.render.resolution_x = sc.render.resolution_y = J.get('res', 512)
sc.view_settings.view_transform = J.get('view', 'Standard')
sc.view_settings.look = J.get('look', 'None')
sc.view_settings.exposure = J.get('exposure', 0.0)
sc.cycles.max_bounces = J.get('bounces', 4)
w = bpy.data.worlds.new("w"); sc.world = w; w.use_nodes = True
bg = w.node_tree.nodes["Background"]; bg.inputs[0].default_value = (0.75, 0.78, 0.85, 1); bg.inputs[1].default_value = J.get('ambient', 0.45)
bpy.ops.import_scene.gltf(filepath=J['model'])
arm0 = next((o for o in bpy.data.objects if o.type == 'ARMATURE'), None)
if 'rot' in J:
    from mathutils import Euler
    for o in bpy.data.objects:
        if o.parent is None:
            o.rotation_mode = 'XYZ'
            q = Euler([math.radians(v) for v in J['rot']], 'XYZ').to_quaternion() @ o.rotation_euler.to_quaternion()
            o.rotation_euler = q.to_euler(); o.location = Euler([math.radians(v) for v in J['rot']], 'XYZ').to_matrix() @ o.location
    bpy.context.view_layer.update()
for a in J.get('attach', []):
    before = set(bpy.data.objects)
    bpy.ops.import_scene.gltf(filepath=a['file'])
    for o in set(bpy.data.objects) - before:
        if o.type == 'MESH' and o.parent is None:
            o.parent = arm0; o.parent_type = 'BONE'; o.parent_bone = a.get('bone', 'handslot.r')
            L = arm0.data.bones[o.parent_bone].length
            o.location = a.get('loc', (0, -L, 0)); o.rotation_euler = (0, 0, 0); o['attached'] = 1
        elif o.type != 'MESH': bpy.data.objects.remove(o)
meshes = [o for o in bpy.data.objects if o.type == 'MESH']
if J.get('drop_mats'):
    import bmesh
    for o in meshes:
        drop = {i for i, m in enumerate(o.data.materials) if m and m.name.split('.')[0] in J['drop_mats']}
        if not drop: continue
        bm = bmesh.new(); bm.from_mesh(o.data)
        bmesh.ops.delete(bm, geom=[f for f in bm.faces if f.material_index in drop], context='FACES')
        bmesh.ops.delete(bm, geom=[v for v in bm.verts if not v.link_faces], context='VERTS')
        bm.to_mesh(o.data); bm.free()
LIQUID = {'Red': (0.85, 0.06, 0.08), 'Blue': (0.05, 0.25, 0.95), 'Green': (0.12, 0.8, 0.25), 'Purple': (0.45, 0.1, 0.9),
          'Orange': (1.0, 0.4, 0.05), 'Yellow': (1.0, 0.8, 0.1), 'Pink': (1.0, 0.25, 0.6), 'Cyan': (0.1, 0.8, 0.9)}
for o in meshes:
    prop = o.parent_type == 'BONE' and o.parent_bone.startswith('handslot') and 'attached' not in o
    hide = ('show' in J and o.name not in J['show']) or o.name in J.get('hide', []) or o.name == 'Icosphere' or (prop and o.name not in J.get('props', []))
    o.hide_render = hide
for o in meshes:
    for m in o.data.materials:
        if m and m.use_nodes:
            p = m.node_tree.nodes.get("Principled BSDF")
            if p:
                p.inputs["Roughness"].default_value = J.get('rough', 0.55)
                p.inputs["Specular IOR Level"].default_value = 0.35
                if J.get('coat'): p.inputs["Coat Weight"].default_value = J['coat']; p.inputs["Coat Roughness"].default_value = 0.25
                base = m.name.split('.')[0]
                if base.startswith('Liquid_') and base[7:] in LIQUID:
                    c = LIQUID[base[7:]]; p.inputs["Base Color"].default_value = (*c, 1)
                    p.inputs["Emission Color"].default_value = (*c, 1); p.inputs["Emission Strength"].default_value = 0.9
                if base == 'Glass':
                    p.inputs["Base Color"].default_value = (0.95, 0.97, 1, 1); p.inputs["Transmission Weight"].default_value = 1.0
                    p.inputs["Roughness"].default_value = 0.04; p.inputs["IOR"].default_value = 1.2
                if base == 'Fire':
                    c = p.inputs["Base Color"].default_value
                    p.inputs["Emission Color"].default_value = (1.0, 0.45, 0.08, 1); p.inputs["Emission Strength"].default_value = J.get('fire', 2.5)
arm = next((o for o in bpy.data.objects if o.type == 'ARMATURE'), None)
def pose(act, frac):
    if arm is None or act == '-': return
    a = bpy.data.actions.get(act) or next(x for x in bpy.data.actions if act.lower() in x.name.lower())
    arm.animation_data_create(); arm.animation_data.action = a
    f0, f1 = a.frame_range; sc.frame_set(int(round(f0 + (f1 - f0) * frac)))
def bounds():
    dg = bpy.context.evaluated_depsgraph_get(); pts = []
    for o in meshes:
        if o.hide_render: continue
        e = o.evaluated_get(dg); m = e.to_mesh(); pts += [e.matrix_world @ v.co for v in m.vertices]; e.to_mesh_clear()
    return pts
frames = J['frames']
pts = []
for act, frac in frames[:J.get('bounds_n', len(frames))]: pose(act, frac); pts += bounds()
yaw, pitch = math.radians(J.get('yaw', 30)), math.radians(J.get('pitch', 8))
fwd = Vector((math.sin(yaw) * math.cos(pitch), -math.cos(yaw) * math.cos(pitch), math.sin(pitch)))  # from target to camera
right = Vector((math.cos(yaw), math.sin(yaw), 0)); up = fwd.cross(right).normalized() * -1
if up.z < 0: up = -up
xs = [p.dot(right) for p in pts]; ys = [p.dot(up) for p in pts]
lo_z = min(p.z for p in pts)
cx, cy = (min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2
span = max(max(xs) - min(xs), max(ys) - min(ys)) * J.get('pad', 1.12)
ctr = right * cx + up * cy + fwd * 0
# Center in depth too.
dz = sum(p.dot(fwd) for p in pts) / len(pts); ctr += fwd * dz
print("BOUNDS", min(xs), max(xs), min(ys), max(ys))
if J.get('bounds_only'): sys.exit(0)
if J.get('auto_ground'):
    span = max(max(xs) - min(xs), max(ys) - min(ys)) * J.get('pad', 1.1)
    cy = min(ys) - span * J.get('ground', 0.07) + span / 2
    ctr = right * cx + up * cy + fwd * dz
if 'span' in J: span = J['span']
if 'center' in J: ctr = Vector(J['center'])
if 'center_cam' in J: ctr = right * J['center_cam'][0] + up * J['center_cam'][1] + fwd * dz
print("FRAMING", [round(x, 3) for x in ctr], round(span, 3), "lo_z", round(lo_z, 3))
s = span / 2.0
cam_loc = ctr + fwd * span * 6
bpy.ops.object.camera_add(location=cam_loc); cam = bpy.context.object
cam.rotation_euler = (-fwd).to_track_quat('-Z', 'Y').to_euler()
cam.data.type = 'ORTHO'; cam.data.ortho_scale = span; cam.data.clip_end = span * 20; sc.camera = cam
def light(name, offs, energy, size, color):
    # offs is in camera space: (right, up, toward-camera)
    loc = ctr + (right * offs[0] + up * offs[1] + fwd * offs[2]) * s
    bpy.ops.object.light_add(type='AREA', location=loc); l = bpy.context.object; l.name = name
    l.data.energy = energy * s * s; l.data.size = size * s; l.data.color = color
    l.rotation_euler = (ctr - loc).to_track_quat('-Z', 'Y').to_euler()
K = J.get('key', 1.0)
light('key', (-2.2, 2.6, 2.6), 520 * K, 2.2, (1.0, 0.92, 0.8))
light('rim', (2.6, 1.6, -2.4), 900 * J.get('rimk', 1.0), 1.0, tuple(J.get('rimc', (0.55, 0.78, 1.0))))
light('rim2', (-2.6, 0.8, -2.4), 380 * J.get('rimk', 1.0), 1.0, (1.0, 0.7, 0.45))
light('fill', (2.6, -0.4, 2.2), 140, 3.5, (0.8, 0.88, 1.0))
if J.get('shadow', True):
    bpy.ops.mesh.primitive_plane_add(size=span * 6, location=(ctr.x, ctr.y, lo_z)); g = bpy.context.object; g.is_shadow_catcher = True
os.makedirs(J['out'], exist_ok=True)
for i, (act, frac) in enumerate(frames):
    pose(act, frac)
    sc.render.filepath = os.path.join(J['out'], f"{J.get('name','f')}_{i:02d}.png")
    bpy.ops.render.render(write_still=True)
print("DONE", J['out'])
