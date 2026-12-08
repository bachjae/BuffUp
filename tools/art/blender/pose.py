"""Renders a KayKit hero frozen in an exercise pose for an icon. usage: pose.py -- job.json
job: {model, out, res, samples, show_prefix, obj_rot:[x,y,z], pose:[[bone, axis, deg], ...], yaw, pitch}
Rotations are about world axes through each bone's head, applied in order (children follow)."""
import bpy, sys, json, math
from mathutils import Matrix, Vector
J = json.load(open(sys.argv[sys.argv.index('--') + 1]))
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
sc.render.engine = 'CYCLES'; sc.cycles.device = 'CPU'; sc.cycles.samples = J.get('samples', 48)
sc.cycles.use_denoising = True; sc.render.film_transparent = True
sc.render.resolution_x = sc.render.resolution_y = J.get('res', 384)
sc.view_settings.view_transform = 'Standard'; sc.view_settings.exposure = J.get('exposure', -0.3)
w = bpy.data.worlds.new("w"); sc.world = w; w.use_nodes = True
bg = w.node_tree.nodes["Background"]; bg.inputs[0].default_value = (0.75, 0.78, 0.85, 1); bg.inputs[1].default_value = 0.45
bpy.ops.import_scene.gltf(filepath=J['model'])
for mn, rgb in J.get('colors', {}).items():
    b = bpy.data.materials[mn].node_tree.nodes['Principled BSDF']; b.inputs['Base Color'].default_value = (*rgb, 1)
arm = next(o for o in bpy.data.objects if o.type == 'ARMATURE')
for o in bpy.data.objects:
    if o.type == 'MESH':
        o.hide_render = not o.name.startswith(J['show_prefix'])
for a in bpy.data.actions: pass
if arm.animation_data: arm.animation_data.action = None
for pb in arm.pose.bones: pb.matrix_basis = Matrix.Identity(4)
bpy.context.view_layer.update()
R = arm.matrix_world.to_3x3().normalized().inverted()
for bone, axis, deg in J.get('pose', []):
    pb = arm.pose.bones[bone]; M = pb.matrix.copy(); h = M.translation.copy()
    pb.matrix = Matrix.Translation(h) @ Matrix.Rotation(math.radians(deg), 4, (R @ Vector({'x':(1,0,0),'y':(0,1,0),'z':(0,0,1)}[axis])).normalized()) @ Matrix.Translation(-h) @ M
    bpy.context.view_layer.update()
from mathutils import Euler
arm.matrix_world = Euler([math.radians(v) for v in J.get('obj_rot', [0, 0, 0])]).to_matrix().to_4x4() @ arm.matrix_world
bpy.context.view_layer.update()
dg = bpy.context.evaluated_depsgraph_get(); pts = []
for o in bpy.data.objects:
    if o.type == 'MESH' and not o.hide_render:
        e = o.evaluated_get(dg); m = e.to_mesh(); pts += [e.matrix_world @ v.co for v in m.vertices]; e.to_mesh_clear()
lo = Vector([min(p[i] for p in pts) for i in range(3)]); hi = Vector([max(p[i] for p in pts) for i in range(3)]); c = (lo + hi) / 2
yaw, pitch = math.radians(J.get('yaw', 0)), math.radians(J.get('pitch', 10))
d = Vector((math.sin(yaw) * math.cos(pitch), -math.cos(yaw) * math.cos(pitch), math.sin(pitch)))
bpy.ops.object.camera_add(location=c + d * 20); cam = bpy.context.object
cam.rotation_euler = (-d).to_track_quat('-Z', 'Y').to_euler(); cam.data.type = 'ORTHO'
cam.data.ortho_scale = (hi - lo).length * 1.0; sc.camera = cam
if J.get('floor'):
    bpy.ops.mesh.primitive_plane_add(size=50, location=(c.x, c.y, lo.z)); F = bpy.context.object; F.is_shadow_catcher = True
if J.get('outline'):
    sc.render.use_freestyle = True; sc.render.line_thickness_mode = 'ABSOLUTE'; sc.render.line_thickness = J['outline']
    ls = bpy.context.view_layer.freestyle_settings.linesets[0].linestyle; ls.color = (0.04, 0.06, 0.17)
    fs = bpy.context.view_layer.freestyle_settings.linesets[0]; fs.select_by_visibility = True; fs.select_silhouette = True; fs.select_border = True; fs.select_crease = False
bpy.ops.object.light_add(type='SUN'); L = bpy.context.object; L.data.energy = 3.2; L.data.angle = math.radians(10)
L.rotation_euler = (Vector((-0.6, 0.5, -0.65)) * -1).to_track_quat('Z', 'Y').to_euler()
sc.render.filepath = J['out']
bpy.ops.render.render(write_still=True)
print("DONE")
