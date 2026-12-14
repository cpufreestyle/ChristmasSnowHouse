from pathlib import Path
import json,base64,re
web=Path('web')
out=Path('release/Guide')
out.mkdir(parents=True,exist_ok=True)
def data(mime,b):
 return 'data:'+mime+';base64,'+base64.b64encode(b).decode()
imports={}
for path in (web/'lib').rglob('*.js'):
 s=path.read_text()
 for other in (web/'lib').rglob('*.js'):
  s=re.sub(r"""(['"])(?:\.\.?/)+(?:utils/)?"""+re.escape(other.name)+r"""\1""",lambda m:"'"+other.name+"'",s)
 imports[path.name]=data('text/javascript',s.encode())
imports['three']=imports.pop('three.module.js')
world=(web/'forge.js').read_text()
world=world.replace('moon.png',data('image/png',(web/'moon.png').read_bytes()))
world=re.sub(r"'\./lib/(?:utils/|loaders/)?","'",world)
models={p.stem:data('model/gltf-binary',p.read_bytes()) for p in (web/'models').glob('*.glb') if p.stem not in ('whale','bot')}
world='const embedded='+json.dumps(models)+'\n'+world.replace("'models/'+n+'.glb'","embedded[n]").replace("stardust.mp3",data('audio/mpeg',(web/'stardust.mp3').read_bytes()))
html=(web/'forge.html').read_text().replace('{"imports":{"three":"./lib/three.module.js"}}',json.dumps(dict(imports=imports))).replace('src="./forge.js">','>'+world)
(out/'Toyverse.html').write_text(html+'\n<!-- '+(web/'lib/LICENSE').read_text()+' -->',encoding='utf8')
