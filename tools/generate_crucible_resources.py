"""Generate the Crucible's refractory blocks, controller, and initial alloy resources."""
from PIL import Image, ImageDraw


def frame_texture():
    image = Image.new('RGBA', (16, 16), '#55362f')
    draw = ImageDraw.Draw(image)
    bricks = ('#965240', '#844737', '#a76048', '#90543e')
    for row in range(4):
        for column in range(-1, 3):
            x = column * 8 - (4 if row % 2 else 0)
            y = row * 4
            draw.rectangle((x, y, x + 6, y + 2), fill=bricks[(row + column * 3) % len(bricks)])
            draw.line((x, y, x + 6, y), fill='#b57155')
            draw.point((x + 4, y + 2), fill='#743e33')
    for x in (0, 15):
        draw.line((x, 0, x, 15), fill='#574846')
        for y in (1, 7, 13):
            draw.point((x, y), fill='#96766a')
    return image


def controller_texture():
    image = frame_texture()
    draw = ImageDraw.Draw(image)
    draw.rectangle((2, 2, 13, 13), fill='#596467', outline='#302d2b')
    draw.line((3, 3, 12, 3), fill='#8e9b99')
    draw.rectangle((4, 5, 11, 9), fill='#222e32', outline='#414c4e')
    draw.line((5, 7, 10, 7), fill='#608f9f')
    draw.line((5, 11, 9, 11), fill='#8f5540')
    draw.point((11, 11), fill='#ec9566')
    return image


def blue_iron_texture():
    # Hand-shaded in blue within the vanilla iron ingot's 16x16 silhouette.
    palette = {
        'o': '#203c64',  # outline
        'H': '#c4edfd',  # bright highlight
        'h': '#94d0ef',  # light top face
        's': '#6cb6e0',  # shaded top face
        'm': '#3d80b2',  # side face
        'd': '#2c5f93',  # side-face shadow
    }
    rows = (
        '..........oo',
        '.......oooHho',
        '....oooHHHhhso',
        '.oooHHHHhhhhsso',
        'oHHHHHhhhhsssddo',
        'oHHHhhhhsssddmmo',
        'oHhhhhsssddmmmmo',
        'ohhhsssddmmmmmdo',
        'ossddmmmmmmddoo',
        '.odmmmmmmddoo',
        '..odmddooo',
        '...oooo',
    )
    image = Image.new('RGBA', (16, 16))
    draw = ImageDraw.Draw(image)
    for y, row in enumerate(rows, start=2):
        for x, pixel in enumerate(row):
            if pixel != '.':
                draw.point((x, y), fill=palette[pixel])
    return image


def generate(write, texture, lang):
    lang.update({
        'block.vortechsinc.crucible_frame': 'Crucible Frame',
        'block.vortechsinc.crucible_controller': 'Crucible Controller',
        'item.vortechsinc.blue_iron_ingot': 'Blue Iron Ingot',
        'screen.vortechsinc.crucible.inputs': 'Inputs',
        'screen.vortechsinc.crucible.output': 'Output',
        'screen.vortechsinc.crucible.energy': '%s / %s FE',
        'screen.vortechsinc.crucible.status.0': 'Incomplete structure',
        'screen.vortechsinc.crucible.status.1': 'Multiple possible chambers',
        'screen.vortechsinc.crucible.status.2': 'Assembled - waiting for recipe',
        'screen.vortechsinc.crucible.status.3': 'Processing - 40 FE/t',
        'screen.vortechsinc.crucible.status.4': 'Output blocked',
        'screen.vortechsinc.crucible.status.5': 'Insufficient power',
    })

    for name, image, pattern, key, count in (
        ('crucible_frame', frame_texture(), ['BBB', 'BRB', 'BBB'],
         {'B': 'minecraft:brick', 'R': '#c:ingots/red_copper'}, 5),
        ('crucible_controller', controller_texture(), ['PRP', 'ICI', 'PRP'],
         {'P': 'vortechsinc:iron_plate', 'R': '#c:ingots/red_copper',
          'I': 'vortechsinc:iron_rod', 'C': 'vortechsinc:copper_coil'}, 1),
    ):
        block_id = f'vortechsinc:{name}'
        block_model = f'vortechsinc:block/{name}'
        texture(f'block/{name}', image)
        write(f'assets/vortechsinc/models/block/{name}.json', {
            'parent': 'minecraft:block/cube_all', 'textures': {'all': block_model}})
        write(f'assets/vortechsinc/blockstates/{name}.json', {'variants': {'': {'model': block_model}}})
        write(f'assets/vortechsinc/models/item/{name}.json', {'parent': block_model})
        write(f'assets/vortechsinc/items/{name}.json', {
            'model': {'type': 'minecraft:model', 'model': f'vortechsinc:item/{name}'}})
        write(f'data/vortechsinc/loot_table/blocks/{name}.json', {
            'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [
                {'type': 'minecraft:item', 'name': block_id}],
                'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
        write(f'data/vortechsinc/recipe/{name}.json', {
            'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pattern,
            'key': key, 'result': {'id': block_id, 'count': count}})
        write(f'data/vortechsinc/advancement/recipes/{name}.json', {
            'parent': 'minecraft:recipes/root',
            'criteria': {'has_red_copper': {'trigger': 'minecraft:inventory_changed',
                         'conditions': {'items': [{'items': ['vortechsinc:red_copper_ingot']}]}}},
            'requirements': [['has_red_copper']], 'rewards': {'recipes': [block_id]}})

    texture('item/blue_iron_ingot', blue_iron_texture())
    write('assets/vortechsinc/models/item/blue_iron_ingot.json', {
        'parent': 'minecraft:item/generated', 'textures': {'layer0': 'vortechsinc:item/blue_iron_ingot'}})
    write('assets/vortechsinc/items/blue_iron_ingot.json', {
        'model': {'type': 'minecraft:model', 'model': 'vortechsinc:item/blue_iron_ingot'}})
    write('data/c/tags/item/ingots/blue_iron.json', {'replace': False, 'values': ['vortechsinc:blue_iron_ingot']})
    write('data/vortechsinc/recipe/crucible/blue_iron_ingot.json', {
        'type': 'vortechsinc:crucible', 'first': 'minecraft:iron_ingot', 'second': 'minecraft:lapis_lazuli',
        'result': {'id': 'vortechsinc:blue_iron_ingot', 'count': 1}, 'processing_time': 200})
