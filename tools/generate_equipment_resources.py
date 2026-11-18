"""Original Red Copper equipment and charging-station assets."""
from PIL import Image, ImageDraw


def generate(write, texture, lang):
    lang.update({
        'item.vortechsinc.red_copper_drill': 'Red Copper Drill',
        'item.vortechsinc.red_copper_power_cell': 'Red Copper Power Cell',
        'block.vortechsinc.red_copper_charging_station': 'Red Copper Charging Station',
        'screen.vortechsinc.drill': 'Drill Power Cell',
        'tooltip.vortechsinc.charge': '%s / %s FE',
        'tooltip.vortechsinc.cell_tier': 'Universal Red Copper tier cell',
        'tooltip.vortechsinc.no_cell': 'No power cell installed',
        'tooltip.vortechsinc.swap': 'Sneak-right-click to exchange cell',
        'screen.vortechsinc.charger.0': 'Insert one power cell',
        'screen.vortechsinc.charger.1': 'Charging - up to 200 FE/t',
        'screen.vortechsinc.charger.2': 'Waiting for power',
        'screen.vortechsinc.charger.3': 'Fully charged',
        'screen.vortechsinc.drill.0': 'No cell - hand mining',
        'screen.vortechsinc.drill.1': 'Ready - 25 FE/block',
        'screen.vortechsinc.drill.2': 'Depleted - hand mining',
    })
    write('assets/vortechsinc/lang/en_us.json', lang)
    for name in ['red_copper_drill', 'red_copper_power_cell']:
        image = Image.new('RGBA', (16, 16))
        d = ImageDraw.Draw(image)
        if name.endswith('cell'):
            d.rectangle((5, 1, 10, 2), fill='#c5cbd0')
            d.rectangle((3, 3, 12, 14), fill='#363c42', outline='#a5adb0')
            d.rectangle((4, 5, 11, 12), fill='#b84f59')
            d.line((5, 6, 5, 11), fill='#f0a08c')
            d.line((7, 7, 9, 7), fill='#3b3436')
            d.line((8, 6, 8, 8), fill='#3b3436')
        else:
            d.polygon([(7, 2), (14, 1), (13, 4), (9, 7)], fill='#c6d2d7', outline='#606c75')
            d.line((9, 3, 11, 5), fill='#525e67')
            d.line((11, 2, 13, 4), fill='#525e67')
            d.polygon([(3, 4), (8, 4), (10, 7), (7, 10), (2, 8)], fill='#b84f59', outline='#71313d')
            d.rectangle((3, 9, 5, 13), fill='#454c53')
            d.rectangle((1, 13, 7, 15), fill='#b84f59', outline='#71313d')
            d.line((3, 5, 6, 5), fill='#f0a08c')
        texture(f'item/{name}', image)
        write(f'assets/vortechsinc/models/item/{name}.json', {
            'parent': 'minecraft:item/handheld' if name.endswith('drill') else 'minecraft:item/generated',
            'textures': {'layer0': f'vortechsinc:item/{name}'}})

    name = 'red_copper_charging_station'
    for face in ['side', 'top', 'front', 'front_on']:
        image = Image.new('RGBA', (16, 16), '#363c42')
        d = ImageDraw.Draw(image)
        d.rectangle((1, 1, 14, 14), fill='#747b80', outline='#a0a4a4')
        d.line((1, 13, 14, 13), fill='#b84f59')
        if face.startswith('front'):
            d.rectangle((5, 3, 10, 10), fill='#293037', outline='#b84f59')
            d.rectangle((6, 5, 9, 9), fill='#ffc16f' if face.endswith('on') else '#535d62')
            d.line((6, 11, 9, 11), fill='#a0a4a4')
        elif face == 'top':
            d.rectangle((4, 5, 11, 9), fill='#293037', outline='#b84f59')
            d.line((6, 7, 9, 7), fill='#d1c1a5')
        else:
            for y in [5, 7, 9]: d.line((4, y, 11, y), fill='#454c53')
        texture(f'block/{name}_{face}', image)
    variants = {}
    for lit in [False, True]:
        suffix = '_on' if lit else ''
        write(f'assets/vortechsinc/models/block/{name}{suffix}.json', {
            'parent': 'minecraft:block/orientable', 'textures': {
                'top': f'vortechsinc:block/{name}_top', 'side': f'vortechsinc:block/{name}_side',
                'front': f'vortechsinc:block/{name}_front{suffix}'}})
        for facing, rotation in [('north', 0), ('east', 90), ('south', 180), ('west', 270)]:
            variants[f'facing={facing},lit={str(lit).lower()}'] = {'model': f'vortechsinc:block/{name}{suffix}', 'y': rotation}
    write(f'assets/vortechsinc/blockstates/{name}.json', {'variants': variants})
    write(f'assets/vortechsinc/models/item/{name}.json', {'parent': f'vortechsinc:block/{name}'})
    recipes = {
        'red_copper_power_cell': ([' P ', 'RIP'], {'P': 'vortechsinc:red_copper_plate', 'R': '#c:ingots/red_copper', 'I': 'minecraft:iron_ingot'}),
        'red_copper_drill': ([' IG', ' CI', 'R  '], {'I': 'vortechsinc:iron_rod', 'G': 'vortechsinc:iron_gear',
                                                 'C': 'vortechsinc:copper_coil', 'R': '#c:ingots/red_copper'}),
        name: (['RIR', 'ICI', 'RIR'], {'R': '#c:ingots/red_copper', 'I': 'minecraft:iron_ingot', 'C': 'vortechsinc:red_copper_cable'}),
    }
    unlock_items = {
        'red_copper_power_cell': 'vortechsinc:red_copper_plate',
        'red_copper_drill': 'vortechsinc:iron_gear',
        name: 'vortechsinc:red_copper_ingot',
    }
    for item, (pattern, key) in recipes.items():
        write(f'data/vortechsinc/recipe/{item}.json', {
            'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pattern, 'key': key,
            'result': {'id': f'vortechsinc:{item}', 'count': 1}})
        write(f'data/vortechsinc/advancement/recipes/{item}.json', {
            'parent': 'minecraft:recipes/root', 'criteria': {'has_ingredient': {
                'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': [unlock_items[item]]}]}}},
            'requirements': [['has_ingredient']], 'rewards': {'recipes': [f'vortechsinc:{item}']}})
    write(f'data/vortechsinc/loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{
        'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'vortechsinc:{name}'}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    write('data/minecraft/tags/block/mineable/pickaxe.json', {'replace': False, 'values': [
        'vortechsinc:electric_furnace', 'vortechsinc:fuel_generator', 'vortechsinc:red_copper_cable', f'vortechsinc:{name}']})
