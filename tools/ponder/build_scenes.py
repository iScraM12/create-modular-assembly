# Create: Modular Assembly - builds the Ponder scene structures in the dev server and saves them with structure blocks.
# Written with the help of Claude, an AI assistant by Anthropic.
# Usage: start the dev server (RCON on, see AGENTS.md), then: python3 tools/ponder/build_scenes.py [scene names]
# The structures land in run/ponder/; copy them to
# src/main/resources/assets/create_modular_assembly/ponder/.
import subprocess, sys, os, time

HERE = os.path.dirname(os.path.abspath(__file__))
RCON = os.path.join(HERE, '..', 'rcon.py')


def run(commands):
    path = '/tmp/ponder_build.txt'
    with open(path, 'w') as f:
        f.write('\n'.join(commands) + '\n')
    out = subprocess.run(['python3', RCON, path], capture_output=True, text=True).stdout
    for line in out.splitlines():
        if 'Could not' in line or 'Unknown' in line or 'Incorrect' in line or 'Expected' in line:
            print('  !', line)


def plate(x0, y0, z0, sx, sz):
    """Create's style of base plate: snow and white concrete in a checker."""
    cmds = []
    for x in range(sx):
        for z in range(sz):
            block = 'minecraft:snow_block' if (x + z) % 2 == 0 else 'minecraft:white_concrete'
            cmds.append(f'setblock {x0 + x} {y0} {z0 + z} {block}')
    return cmds


ONLY = set(sys.argv[1:])


def scene(name, origin, size, blocks, after=()):
    if ONLY and name not in ONLY:
        return
    x0, y0, z0 = origin
    sx, sy, sz = size
    cmds = [f'forceload add {x0 - 2} {z0 - 2} {x0 + sx + 2} {z0 + sz + 2}',
            f'fill {x0 - 1} {y0 - 1} {z0 - 1} {x0 + sx} {y0 + sy} {z0 + sz} minecraft:air']
    cmds += plate(x0, y0, z0, sx, sz)
    run(cmds)
    # Create breaks a removed belt's other segments a tick later, which would also break belts placed right away.
    time.sleep(1)
    cmds = []
    for (x, y, z, state) in blocks:
        cmds.append(f'setblock {x0 + x} {y0 + y} {z0 + z} {state}')
    run(cmds)
    time.sleep(1.5)
    run([f'data merge block {x0 + x} {y0 + y} {z0 + z} {data}' for (x, y, z, data) in after])
    time.sleep(2)
    # Vanilla structure blocks write files only from their screen; the mod's development command does it.
    run([f'modularassembly savestructure {name} {x0} {y0} {z0} {x0 + sx - 1} {y0 + sy - 1} {z0 + sz - 1}'])
    print('saved', name)


PACKAGER = 'create_modular_assembly:assembly_packager'

# 1. A station: Depot, Mechanical Press above it (powered by a Creative Motor), Assembly Packager, Frogport.
scene('station', (300, 100, 300), (7, 5, 7), [
    (3, 1, 3, 'create:depot'),
    (3, 3, 3, 'create:mechanical_press[facing=north]'),
    (3, 3, 4, 'create:creative_motor[facing=north]'),
    (4, 1, 3, f'{PACKAGER}[facing=east]'),
    (4, 2, 3, 'create:package_frogport'),
], after=[
    # The station serves the press step; it gives its Frogport the address itself.
    (4, 1, 3, '{StationAddress:"press"}'),
])

# 2. A start station: chest of base items, Assembly Packager in front of it, Frogport, a lever beside it.
scene('start_station', (320, 100, 300), (7, 4, 7), [
    (2, 1, 3, 'minecraft:chest[facing=east]'),
    (3, 1, 3, f'{PACKAGER}[facing=east]'),
    (3, 2, 3, 'create:package_frogport'),
    (3, 1, 2, 'minecraft:lever[face=floor,facing=east,powered=false]'),
], after=[
    (2, 1, 3, '{Items:[{Slot:0b,id:"create:golden_sheet",count:32}]}'),
    (3, 1, 3, '{StartRecipe:"create:sequenced_assembly/precision_mechanism",BatchSize:4}'),
])

# 3. Three stations side by side for the Address Book: Depots with Deployers above, packagers facing away, Frogports.
blocks = []
for x in (2, 4, 6):
    blocks += [(x, 1, 2, 'create:depot'), (x, 3, 2, 'create:deployer[facing=down,axis_along_first=true]'),
               (x, 1, 3, f'{PACKAGER}[facing=south]'), (x, 2, 3, 'create:package_frogport')]
scene('address_book', (340, 100, 300), (9, 5, 7), blocks, after=[
    (2, 1, 3, '{StationAddress:"deploy/cogwheel"}'),
    (4, 1, 3, '{StationAddress:"deploy/large_cogwheel"}'),
    (6, 1, 3, '{StationAddress:"deploy/nuggets_iron"}'),
    (2, 3, 2, '{HeldItem:{id:"create:cogwheel",count:1}}'),
    (4, 3, 2, '{HeldItem:{id:"create:large_cogwheel",count:1}}'),
    (6, 3, 2, '{HeldItem:{id:"minecraft:iron_nugget",count:1}}'),
])

# 4. Cutting stations: a two-block one (Saw pushing +X into the packager) and a three-block one.
scene('cutting', (360, 100, 300), (7, 3, 7), [
    (3, 1, 2, 'create:mechanical_saw[facing=up,axis_along_first=false]'),
    (3, 1, 1, 'create:creative_motor[facing=south]'),
    (4, 1, 2, f'{PACKAGER}[facing=east]'),
    (4, 2, 2, 'create:package_frogport'),
    (3, 1, 4, 'create:mechanical_saw[facing=up,axis_along_first=false]'),
    (3, 1, 3, 'create:creative_motor[facing=south]'),
    (2, 1, 4, f'{PACKAGER}[facing=west]'),
    (2, 2, 4, 'create:package_frogport'),
    (4, 1, 4, f'{PACKAGER}[facing=east]'),
    (4, 2, 4, 'create:package_frogport'),
], after=[
    (4, 1, 2, '{StationAddress:"cut"}'),
    (2, 1, 4, '{StationAddress:"cut"}'),
])

# 5. A line: entry, a belt running +X with two Deployers and a Press over it, exit.
belt = lambda x, part, extra: (x, 1, 4, f'create:belt[facing=east,slope=horizontal,part={part},casing=false]{extra}')
ctl = '{Controller:[I;%d,101,304],Index:%d,Length:6,Casing:"NONE"}'
scene('line', (380, 100, 300), (10, 5, 10), [
    (2, 1, 5, 'create:creative_motor[facing=north]'),
    belt(2, 'start', '{IsController:1b,Index:0,Length:6,Casing:"NONE"}'),
    belt(3, 'middle', ctl % (382, 1)),
    belt(4, 'middle', ctl % (382, 2)),
    belt(5, 'middle', ctl % (382, 3)),
    belt(6, 'middle', ctl % (382, 4)),
    belt(7, 'end', ctl % (382, 5)),
    (3, 3, 4, 'create:deployer[facing=down,axis_along_first=false]'),
    (3, 3, 5, 'create:creative_motor[facing=north]'),
    (4, 3, 4, 'create:deployer[facing=down,axis_along_first=false]'),
    (4, 3, 5, 'create:creative_motor[facing=north]'),
    (6, 3, 4, 'create:mechanical_press[facing=north]'),
    (6, 3, 5, 'create:creative_motor[facing=north]'),
    (1, 1, 4, f'{PACKAGER}[facing=west]'),
    (1, 2, 4, 'create:package_frogport'),
    (8, 1, 4, f'{PACKAGER}[facing=east]'),
    (8, 2, 4, 'create:package_frogport'),
])
