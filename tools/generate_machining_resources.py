"""Generate Machining Table resources and the initial part catalog."""
from PIL import Image, ImageDraw


def part_texture(shape, palette):
    outline, metal, shine = palette
    image = Image.new('RGBA', (16, 16))
    draw = ImageDraw.Draw(image)
    if shape == 'plate':
        points = [(1, 10), (6, 4), (14, 4), (14, 7), (9, 13), (1, 13)]
        draw.polygon(points, fill=metal, outline=outline)
        draw.line([(2, 10), (8, 10), (13, 5)], fill=shine)
        draw.line([(8, 11), (8, 12), (9, 12), (13, 7)], fill=outline)
    elif shape == 'rod':
        draw.polygon([(1, 11), (11, 1), (14, 1), (15, 4), (4, 15), (1, 14)], fill=metal, outline=outline)
        draw.line([(3, 11), (12, 2), (13, 2)], fill=shine)
        draw.line([(2, 12), (4, 13), (4, 14)], fill=outline)
    elif shape == 'gear':
        points = [(6, 1), (9, 1), (9, 3), (11, 4), (13, 3), (14, 5), (13, 7),
                  (15, 7), (15, 10), (12, 10), (11, 11), (12, 13), (10, 15),
                  (8, 13), (6, 13), (4, 15), (2, 13), (3, 11), (2, 10),
                  (0, 10), (0, 7), (2, 7), (3, 6), (1, 4), (3, 2), (5, 4), (6, 3)]
        draw.polygon(points, fill=metal, outline=outline)
        draw.line([(4, 6), (6, 4), (8, 4), (10, 5)], fill=shine)
        draw.rectangle((6, 7, 9, 10), outline=outline)
        draw.rectangle((7, 8, 8, 9), fill=(0, 0, 0, 0))
    else:
        draw.rounded_rectangle((2, 4, 13, 12), radius=3, fill=outline)
        draw.rectangle((3, 5, 12, 11), fill=metal)
        for x in (4, 7, 10):
            draw.line([(x, 5), (x + 2, 7), (x + 2, 9), (x, 11)], fill=shine)
            draw.line([(x + 1, 5), (x + 3, 7), (x + 3, 9), (x + 1, 11)], fill=outline)
        draw.line([(2, 8), (0, 10), (0, 12)], fill=metal)
        draw.line([(13, 8), (15, 6), (15, 3)], fill=metal)
    return image


def table_texture(face):
    image = Image.new('RGBA', (16, 16), '#394047')
    draw = ImageDraw.Draw(image)
    draw.rectangle((1, 1, 14, 14), fill='#697379', outline='#a6aca9')
    draw.line((1, 13, 14, 13), fill='#914c3f')
    draw.line((1, 14, 14, 14), fill='#4a3c39')
    for x, y in [(2, 2), (13, 2), (2, 12), (13, 12)]:
        draw.point((x, y), fill='#2e3438')
    if face == 'top':
        draw.rectangle((3, 3, 12, 12), fill='#434b51', outline='#232a2e')
        for y in (5, 8, 11):
            draw.line((4, y, 11, y), fill='#91a1a5')
        draw.rectangle((6, 6, 9, 9), fill='#b56549', outline='#5f362c')
    elif face == 'front':
        draw.rectangle((3, 4, 12, 11), fill='#31393e', outline='#22282d')
        draw.rectangle((4, 7, 11, 9), fill='#9da9aa')
        draw.rectangle((7, 4, 8, 9), fill='#c47b54')
        draw.line((5, 10, 10, 10), fill='#503c35')
    else:
        for y in (5, 7, 9):
            draw.line((4, y, 11, y), fill='#424c50')
    return image


def generate(write, texture, lang):
    palettes = {
        'iron': ('#424b55', '#8b9ba5', '#d6e0e3'),
        'copper': ('#713a2f', '#bf7655', '#ffd0a1'),
        'gold': ('#84572d', '#dba93c', '#fff08a'),
        'red_copper': ('#702e3b', '#bb5162', '#ffa399'),
    }
    for material, palette in palettes.items():
        namespace = 'vortechsinc' if material == 'red_copper' else 'minecraft'
        for shape in ('plate', 'rod', 'gear', 'coil'):
            part = f'{material}_{shape}'
            lang[f'item.vortechsinc.{part}'] = part.replace('_', ' ').title()
            write(f'assets/vortechsinc/items/{part}.json', {
                'model': {'type': 'minecraft:model', 'model': f'vortechsinc:item/{part}'}})
            write(f'assets/vortechsinc/models/item/{part}.json', {
                'parent': 'minecraft:item/generated', 'textures': {'layer0': f'vortechsinc:item/{part}'}})
            texture(f'item/{part}', part_texture(shape, palette))
            write(f'data/vortechsinc/recipe/machining/{part}.json', {
                'type': 'vortechsinc:machining',
                'ingredient': f'{namespace}:{material}_ingot',
                'input_count': 1, 'result': {'id': f'vortechsinc:{part}', 'count': 1},
                'processing_time': 20})

    name = 'machining_table'
    lang['block.vortechsinc.machining_table'] = 'Machining Table'
    for key, value in {
        'input': 'Input',
        'parts': 'Make a part',
        'output': 'Output',
        'insert': 'Insert ingots to see parts',
        'select': 'Click one / Shift-click batch',
        'energy': '%s / %s FE',
        'status.1': 'Machining (%s queued)',
        'status.2': 'Output blocked (%s queued)',
        'status.3': 'Needs power (%s queued)',
    }.items():
        lang[f'screen.vortechsinc.{name}.{key}'] = value

    faces = ('top', 'front', 'side')
    for face in faces:
        texture(f'block/{name}_{face}', table_texture(face))
    write(f'assets/vortechsinc/models/block/{name}.json', {
        'parent': 'minecraft:block/orientable',
        'textures': {face: f'vortechsinc:block/{name}_{face}' for face in faces}})
    write(f'assets/vortechsinc/blockstates/{name}.json', {'variants': {
        f'facing={facing}': {'model': f'vortechsinc:block/{name}', 'y': rotation}
        for facing, rotation in zip(('north', 'east', 'south', 'west'), (0, 90, 180, 270))}})
    write(f'assets/vortechsinc/models/item/{name}.json', {'parent': f'vortechsinc:block/{name}'})
    write(f'assets/vortechsinc/items/{name}.json', {
        'model': {'type': 'minecraft:model', 'model': f'vortechsinc:item/{name}'}})
    write(f'data/vortechsinc/loot_table/blocks/{name}.json', {
        'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [
            {'type': 'minecraft:item', 'name': f'vortechsinc:{name}'}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    write(f'data/vortechsinc/recipe/{name}.json', {
        'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': ['IRI', ' C ', 'IRI'],
        'key': {'I': 'minecraft:iron_ingot', 'R': '#c:ingots/red_copper', 'C': 'minecraft:crafting_table'},
        'result': {'id': f'vortechsinc:{name}', 'count': 1}})
    write(f'data/vortechsinc/advancement/recipes/{name}.json', {
        'parent': 'minecraft:recipes/root',
        'criteria': {'has_ingredient': {'trigger': 'minecraft:inventory_changed',
                     'conditions': {'items': [{'items': ['vortechsinc:red_copper_ingot']}]}}},
        'requirements': [['has_ingredient']], 'rewards': {'recipes': [f'vortechsinc:{name}']}})
