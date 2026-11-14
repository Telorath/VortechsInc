"""Original v0.2 machine/cable assets, called by generate_resources.py."""
from PIL import Image, ImageDraw


def generate(write, texture, lang):
    lang.update({
        'block.vortechsinc.fuel_generator': 'Fuel Generator',
        'block.vortechsinc.red_copper_cable': 'Red Copper Cable',
        'screen.vortechsinc.fuel': 'Fuel',
        'screen.vortechsinc.remainder': 'Return',
        'screen.vortechsinc.burn_remaining': '%s fuel ticks remaining',
        'screen.vortechsinc.generator.0': 'Needs fuel',
        'screen.vortechsinc.generator.1': 'Generating - 40 FE/t',
        'screen.vortechsinc.generator.2': 'Buffer full - paused',
        'screen.vortechsinc.generator.3': 'Return slot blocked',
    })
    write('assets/vortechsinc/lang/en_us.json', lang)
    for face in ['side', 'top', 'front', 'front_on']:
        image = Image.new('RGBA', (16, 16), '#3d4248')
        d = ImageDraw.Draw(image)
        d.rectangle((1, 1, 14, 14), fill='#747b80', outline='#a0a4a4')
        d.line((1, 13, 14, 13), fill='#b95743')
        for x, y in [(2, 2), (13, 2), (2, 12), (13, 12)]:
            d.point((x, y), fill='#343a40')
        if face.startswith('front'):
            d.rectangle((4, 3, 11, 11), fill='#282e34', outline='#b95743')
            for y in [5, 7, 9]:
                d.line((5, y, 10, y), fill='#ffc16f' if face.endswith('on') else '#4f555a')
            d.point((12, 4), fill='#ef8e49' if face.endswith('on') else '#693b32')
        elif face == 'top':
            d.rectangle((4, 4, 11, 10), fill='#454b50', outline='#c76a4d')
            d.line((6, 6, 9, 8), fill='#a0a4a4', width=2)
        else:
            for x in [4, 6, 8, 10]:
                d.line((x, 4, x, 10), fill='#343a40')
        texture(f'block/fuel_generator_{face}', image)

    for lit in [False, True]:
        name = 'fuel_generator' + ('_on' if lit else '')
        write(f'assets/vortechsinc/models/block/{name}.json', {
            'parent': 'minecraft:block/orientable', 'textures': {
                'top': 'vortechsinc:block/fuel_generator_top',
                'side': 'vortechsinc:block/fuel_generator_side',
                'front': 'vortechsinc:block/fuel_generator_front' + ('_on' if lit else '')}})
    variants = {}
    for direction, rotation in [('north', 0), ('east', 90), ('south', 180), ('west', 270)]:
        for lit in [False, True]:
            variants[f'facing={direction},lit={str(lit).lower()}'] = {
                'model': 'vortechsinc:block/fuel_generator' + ('_on' if lit else ''), 'y': rotation}
    write('assets/vortechsinc/blockstates/fuel_generator.json', {'variants': variants})
    write('assets/vortechsinc/models/item/fuel_generator.json', {'parent': 'vortechsinc:block/fuel_generator'})

    image = Image.new('RGBA', (16, 16), '#843540')
    d = ImageDraw.Draw(image)
    d.rectangle((1, 1, 14, 14), fill='#b84f59', outline='#e18a83')
    d.line((3, 2, 3, 13), fill='#f0a08c')
    d.line((12, 2, 12, 13), fill='#642a36')
    texture('block/red_copper_cable', image)
    directions = ['down', 'up', 'north', 'south', 'west', 'east']

    def element(start, end):
        return {'from': start, 'to': end, 'faces': {
            direction: {'texture': '#cable', 'uv': [0, 0, 16, 16]} for direction in directions}}

    def model(elements):
        return {'parent': 'minecraft:block/block', 'textures': {
            'cable': 'vortechsinc:block/red_copper_cable', 'particle': 'vortechsinc:block/red_copper_cable'},
            'elements': elements}

    write('assets/vortechsinc/models/block/red_copper_cable_core.json', model([element([6, 6, 6], [10, 10, 10])]))
    arms = {'down': ([6, 0, 6], [10, 6, 10]), 'up': ([6, 10, 6], [10, 16, 10]),
            'north': ([6, 6, 0], [10, 10, 6]), 'south': ([6, 6, 10], [10, 10, 16]),
            'west': ([0, 6, 6], [6, 10, 10]), 'east': ([10, 6, 6], [16, 10, 10])}
    parts = [{'apply': {'model': 'vortechsinc:block/red_copper_cable_core'}}]
    for direction, (start, end) in arms.items():
        write(f'assets/vortechsinc/models/block/red_copper_cable_{direction}.json', model([element(start, end)]))
        parts.append({'when': {direction: 'true'}, 'apply': {'model': f'vortechsinc:block/red_copper_cable_{direction}'}})
    write('assets/vortechsinc/blockstates/red_copper_cable.json', {'multipart': parts})
    write('assets/vortechsinc/models/item/red_copper_cable.json', model([element([0, 6, 6], [16, 10, 10])]))

    recipes = {
        'fuel_generator': {'pattern': ['RIR', 'IFI', 'RIR'], 'key': {
            'R': {'tag': 'c:ingots/red_copper'}, 'I': {'item': 'minecraft:iron_ingot'}, 'F': {'item': 'minecraft:furnace'}}, 'count': 1},
        'red_copper_cable': {'pattern': ['RRR'], 'key': {'R': {'tag': 'c:ingots/red_copper'}}, 'count': 6}}
    for name, recipe in recipes.items():
        count = recipe.pop('count')
        write(f'data/vortechsinc/recipe/{name}.json', {
            'type': 'minecraft:crafting_shaped', 'category': 'misc', **recipe,
            'result': {'id': f'vortechsinc:{name}', 'count': count}})
        write(f'data/vortechsinc/advancement/recipes/{name}.json', {
            'parent': 'minecraft:recipes/root', 'criteria': {'has_ingredient': {
                'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': ['vortechsinc:red_copper_ingot']}]}}},
            'requirements': [['has_ingredient']], 'rewards': {'recipes': [f'vortechsinc:{name}']}})
        write(f'data/vortechsinc/loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{
            'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'vortechsinc:{name}'}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    write('data/minecraft/tags/block/mineable/pickaxe.json', {'replace': False, 'values': [
        'vortechsinc:electric_furnace', 'vortechsinc:fuel_generator', 'vortechsinc:red_copper_cable']})
