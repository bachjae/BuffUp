import json
M = "/home/claude/trebeljahr/quaternius-showcase/public/glb/modular_men/Casual.glb"
base = dict(model=M, show_prefix="Casual_", res=320, samples=24, floor=True)
A = lambda d: [['UpperArm.L', 'z', -d], ['UpperArm.R', 'z', d]]
J = {
 'front': dict(yaw=0, pitch=5, pose=[]),
 'pushup': dict(obj_rot=[80, 0, 0], yaw=90, pitch=6, pose=A(90)),
 'squat': dict(yaw=55, pitch=8, pose=[['UpperLeg.L', 'x', -80], ['UpperLeg.R', 'x', -80], ['LowerLeg.L', 'x', 80], ['LowerLeg.R', 'x', 80],
              ['Abdomen', 'x', 25]] + A(90)),
 'situp': dict(obj_rot=[-45, 0, 0], yaw=90, pitch=6, pose=[['UpperLeg.L', 'x', -90], ['UpperLeg.R', 'x', -90], ['LowerLeg.L', 'x', 117], ['LowerLeg.R', 'x', 117]] + A(70)),
 'jack': dict(yaw=10, pitch=6, pose=[['UpperArm.L', 'y', -55], ['UpperArm.R', 'y', 55], ['UpperLeg.L', 'y', -18], ['UpperLeg.R', 'y', 18]]),
}
for k, v in J.items():
    json.dump({**base, **v, 'out': f'/tmp/claude-0/s/545465469410/scratchpad/ex2/{k}.png'}, open(f'/tmp/claude-0/s/545465469410/scratchpad/ex2/{k}.json', 'w'))
