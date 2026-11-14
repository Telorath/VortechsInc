"""Regenerate original pixel textures and Minecraft JSON resources (Python + Pillow)."""
from pathlib import Path
import json, random
from PIL import Image, ImageDraw
ROOT=Path(__file__).resolve().parents[1]/'src/main/resources'
def write(path,data):
 p=ROOT/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(data,indent=2)+'\n', encoding='utf-8', newline='\n')
def texture(name,img):
 p=ROOT/f'assets/vortechsinc/textures/{name}.png';p.parent.mkdir(parents=True,exist_ok=True);img.save(p)
write('pack.mcmeta',{'pack':{'pack_format':34,'description':'Vortechs Inc resources'}})
lang={'itemGroup.vortechsinc':'Vortechs Inc','item.vortechsinc.red_copper_blend':'Red Copper Blend','item.vortechsinc.red_copper_ingot':'Red Copper Ingot','block.vortechsinc.electric_furnace':'Electric Furnace','screen.vortechsinc.status.0':'Idle','screen.vortechsinc.status.1':'Smelting · 20 FE/t','screen.vortechsinc.status.2':'Output blocked','screen.vortechsinc.status.3':'Insufficient power'}
write('assets/vortechsinc/lang/en_us.json',lang)
for name in ['red_copper_blend','red_copper_ingot']:
 write(f'assets/vortechsinc/models/item/{name}.json',{'parent':'minecraft:item/generated','textures':{'layer0':f'vortechsinc:item/{name}'}})
 img=Image.new('RGBA',(16,16));d=ImageDraw.Draw(img)
 if name.endswith('ingot'):
  # Match the familiar vanilla copper ingot silhouette and tiered shading,
  # using a red copper palette rather than copper's orange/green tones.
  d.polygon([(2,8),(5,4),(11,4),(14,7),(13,11),(3,12)],fill='#54252d')
  d.polygon([(3,7),(6,4),(11,4),(13,7),(10,9),(3,9)],fill='#db7770')
  d.polygon([(3,9),(10,9),(13,7),(12,10),(4,11)],fill='#a9474d')
  d.line([(5,6),(10,6),(11,7)],fill='#f4aa91')
 else:
  random.seed(481)
  for i in range(46):
   x=random.randrange(2,14);y=random.randrange(5,13)
   if abs(x-8)+abs(y-9)<8:d.point((x,y),fill=random.choice(['#dc7770','#b84f59','#843540','#f0a08c']))
 texture(f'item/{name}',img)
for face in ['side','top','front','front_on']:
 random.seed(112)
 img=Image.new('RGBA',(16,16),'#3d4248');d=ImageDraw.Draw(img)
 d.rectangle((1,1,14,14),fill='#747b80',outline='#a0a4a4')
 for y in range(2,14):
  for x in range(2,14):
   n=random.randrange(-8,9);d.point((x,y),fill=(112+n,120+n,126+n))
 d.line((1,13,14,13),fill='#b95743');d.line((2,14,13,14),fill='#723c36')
 for x,y in [(2,2),(13,2),(2,12),(13,12)]:d.point((x,y),fill='#343a40')
 if face.startswith('front'):
  d.rectangle((3,4,12,10),fill='#292d33',outline='#42474d')
  d.rectangle((4,5,11,8),fill='#f29952' if face.endswith('on') else '#171e24')
  d.line((4,9,11,9),fill='#df6a44' if face.endswith('on') else '#4a3633')
 elif face=='side':
  for y in [5,7,9]:d.line((4,y,11,y),fill='#3d4349')
 else:
  d.rectangle((4,4,11,10),outline='#42484e');d.line((5,6,8,9,10,6),fill='#c0694d',width=1)
 texture(f'block/electric_furnace_{face}',img)
for lit in [False,True]:
 name='electric_furnace'+('_on' if lit else '')
 write(f'assets/vortechsinc/models/block/{name}.json',{'parent':'minecraft:block/orientable','textures':{'top':'vortechsinc:block/electric_furnace_top','front':'vortechsinc:block/electric_furnace_front'+('_on' if lit else ''),'side':'vortechsinc:block/electric_furnace_side'}})
variants={}
for facing,rotation in [('north',0),('east',90),('south',180),('west',270)]:
 for lit in [False,True]:variants[f'facing={facing},lit={str(lit).lower()}']={'model':'vortechsinc:block/electric_furnace'+('_on' if lit else ''),'y':rotation}
write('assets/vortechsinc/blockstates/electric_furnace.json',{'variants':variants})
write('assets/vortechsinc/models/item/electric_furnace.json',{'parent':'vortechsinc:block/electric_furnace'})
write('data/c/tags/item/ingots/red_copper.json',{'replace':False,'values':['vortechsinc:red_copper_ingot']})
write('data/c/tags/item/ingots.json',{'replace':False,'values':['#c:ingots/red_copper']})
write('data/minecraft/tags/block/mineable/pickaxe.json',{'replace':False,'values':['vortechsinc:electric_furnace']})
recipes={
 'red_copper_blend':{'type':'minecraft:crafting_shapeless','category':'misc','ingredients':[{'item':'minecraft:copper_ingot'},{'item':'minecraft:redstone'}],'result':{'id':'vortechsinc:red_copper_blend','count':1}},
 'electric_furnace':{'type':'minecraft:crafting_shaped','category':'misc','pattern':['RRR','RFR','RRR'],'key':{'R':{'tag':'c:ingots/red_copper'},'F':{'item':'minecraft:furnace'}},'result':{'id':'vortechsinc:electric_furnace','count':1}}
}
for method,time in [('smelting',200),('blasting',100)]:recipes['red_copper_ingot_from_'+method]={'type':'minecraft:'+method,'category':'misc','ingredient':{'item':'vortechsinc:red_copper_blend'},'result':{'id':'vortechsinc:red_copper_ingot'},'experience':0.1,'cookingtime':time}
for name,recipe in recipes.items():
 write(f'data/vortechsinc/recipe/{name}.json',recipe)
 item='minecraft:copper_ingot' if name=='red_copper_blend' else 'vortechsinc:red_copper_ingot' if name=='electric_furnace' else 'vortechsinc:red_copper_blend'
 write(f'data/vortechsinc/advancement/recipes/{name}.json',{'parent':'minecraft:recipes/root','criteria':{'has_ingredient':{'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':[item]}]}}},'requirements':[['has_ingredient']],'rewards':{'recipes':['vortechsinc:'+name]}})
write('data/vortechsinc/loot_table/blocks/electric_furnace.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'vortechsinc:electric_furnace'}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})

from generate_power_resources import generate
generate(write, texture, lang)

from generate_equipment_resources import generate as generate_equipment
generate_equipment(write, texture, lang)
