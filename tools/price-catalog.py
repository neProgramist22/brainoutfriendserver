from pathlib import Path
import json,re,zipfile,base64,hashlib,collections
root=Path(__file__).resolve().parents[1]
C={};L={};regions={};pages={}
for o in json.loads((root/'manifest.json').read_text())['files']:
 if not o['path'].endswith(('base.zip','freeplay.zip','halloween.zip')):continue
 path=next((root/'objects').rglob(o['sha256']+'.bin'))
 assert hashlib.sha256(path.read_bytes()).hexdigest()==o['sha256']
 with zipfile.ZipFile(path) as z:
  obj=json.loads(z.read('content.json'));C.update(obj['content'])
  if obj.get('localization'):
   for k,v in json.loads(z.read(obj['localization']))['data'].items(): L[k]=v.get('RU',k)
  for n in z.namelist():
   if not n.endswith('.atlas'):continue
   for page in re.split(r'\n\s*\n',z.read(n).decode().replace('\r','').strip()):
    lines=page.splitlines();key=o['path']+lines[0]
    pages[key]=z.read(str(Path(n).parent/lines[0]).replace('\\','/'))
    for i,line in enumerate(lines):
     if line.strip().startswith('rotate:') and lines[i+1].strip().startswith('xy:'):
      x,y,w,h=map(int,re.findall(r'\d+',lines[i+1]+','+lines[i+2]))
      regions[lines[i-1].strip()]=[key,x,y,w,h,'true' in line]
def comps(v):
 for x in v.get('components',[]):
  if '@if' in x:
   x=x.get('@then' if 'freeplay == true' in x['@if'] else '@else',{})
  for t in (x if isinstance(x,list) else [x]):
   if isinstance(t,dict):yield t.get('class','').split('.')[-1],t
def label(x):
 return re.sub(r'\{([^{}]+)\}',lambda m:L.get(m[1],m[1]),L.get(x,x))
source=(root/'src/server/src/com/desertkun/brainout/mode/ServerFreeRealization.java').read_text('utf8')
places=collections.defaultdict(list,{'freeplay-ru':['Банк'],'weapon-desert':['Банк · золотой скин'],'instrument-ext-st':['Вышка']})
for place,items in re.findall(r'stockRoom\("([^"]+)",new String\[\]\{([^}]+)',source):
 for k in re.findall('"([^"]+)"',items):places[k].append({'pharm':'Аптека','garage-bonus':'Гараж','apartment':'Квартира'}.get(place,place))
# Captured after initPools and world generation on the offline server.
snapshot=json.loads(Path(__file__).with_name('price-pools.json').read_text('utf8'))
for name,expected in snapshot['hashes'].items():
 if hashlib.sha256((root/name).read_bytes()).hexdigest()!=expected:
  raise ValueError('Refresh server loot snapshot before rebuilding: '+name)
S={}
for name in ['base','freeplay','halloween']:
 with zipfile.ZipFile(root/'server/server/packages'/(name+'.zip')) as z:
  S.update(json.loads(z.read('content.json'))['content'])
for pool,title in [('primaryWeaponsPool','Общий пул · основное'),('secondaryWeaponsPool','Общий пул · вторичное'),('bulletPool','Боеприпасы'),('specialItemsPool','Специальное снаряжение'),('containersPool','Контейнеры')]:
 for id in snapshot[pool]:places[id].append(title)
for rule in S['freeplay-items-spawm']['items']:
 tag=rule.get('tag','')
 if tag not in snapshot['tag'] or rule['item'] not in S or rule.get('amount',1)<=0:continue
 title={'':'Обычные тайники','fridge':'Холодильник','tower':'Вышка','pharm':'Аптека','bunker-safe':'Сейф бункера','bunker-bonus':'Бункер · бонус','bunker':'Бункер'}.get(tag,tag)
 if rule.get('exclusive'):title+=' · один из группы'
 for r in [rule]+rule.get('bonus',[]):places[r['item']].append(title)
for variants in json.loads((root/'server/server/freeplay-dropoff.json').read_text())['green']:
 for variant in variants if isinstance(variants,list) else [variants]:
  for r in variant['items']:places[r['item']].append('Аирдроп · зелёный флаер')
legacy=collections.defaultdict(list);cases=collections.defaultdict(list);variants=collections.defaultdict(list)
tree=S['unlock-tree']['items']
badgeGoals={rule['for'][1]:rule['param'] for key,rule in tree.items() if key.startswith('profile-badge-') and isinstance(rule.get('for'),list) and rule['for'][0]=='kills-from'}
for slotid,slotData in S.items():
 if slotData.get('class')!='content.shop.InstrumentSlotItem':continue
 spec=slotData.get('instrument',{})
 if not isinstance(spec,dict):continue
 id=spec.get('id');lock=tree.get(slotid,{})
 cond=lock.get('for')
 if isinstance(cond,list) and cond[0]=='parts-of':
  legacy[id].append('Сборка · '+str(lock['param'])+' шт.')
 if lock.get('unlockTitle')=='MENU_UNLOCK_QUEST':
  text='Квест «'+label(lock.get('unlockObject',''))+'»'
  if id=='weapon-knife':variants[id].append(text+' · вариант '+label(slotData.get('name',slotid)))
  else:legacy[id].append(text)
 for case in snapshot['meleeCases'].get(slotid,[]):
  text=label(S[case].get('name',case))+' ('+case+')'
  if id=='weapon-knife':variants[id].append(label(slotData.get('name',slotid))+' · '+text)
  else:cases[id].append(text)
for quest in S.values():
 if not quest.get('class','').startswith('content.quest.'):continue
 for reward in quest.get('rewards',[]):
  if not isinstance(reward,dict) or reward.get('action')!='unlock':continue
  spec=S.get(reward.get('id'),{}).get('instrument')
  if isinstance(spec,dict) and not legacy[spec['id']]:
   legacy[spec['id']].append('Квест «'+label(quest.get('name',''))+'»')
rows=[];images={}

for k,v in C.items():
 cl=v.get('class','');typ=cl.split('.')[-1];co=dict(comps(v));item=co.get('ItemComponent',{})
 if not (cl.startswith('content.consumable.') or cl.startswith('content.instrument.') and typ!='InstrumentSkin' or 'ItemComponent' in co and cl.startswith('content.bullet.')):continue
 skin=C.get(v.get('defaultSkin'),{});slot=C.get(skin.get('slot'),{})
 name={'freeplay-ru':'Бумажный рубль','freeplay-keys-tunnel':'Ключ от тоннеля · без названия','boar-bullet':'Кабан · служебный объект'}.get(k) or label(v.get('name') or skin.get('name') or slot.get('name') or k)
 tags=item.get('consumableTags',[]);tags=[tags] if isinstance(tags,str) else tags
 value=co.get('FreePlayValuableComponent',{}).get('value')
 cat=('Деньги' if k=='freeplay-ru' else 'Ценности' if value!=None else 'Чертежи' if 'blueprint' in k else 'Ключи и доступ' if 'key' in k or typ=='FlashDrive' else 'Боеприпасы' if '.bullet.' in cl else 'Одежда и броня' if typ=='Armor' or k in ['friends-winter-jacket','friends-hazmat-suit'] else 'Еда и напитки' if 'fridge' in tags else 'Медицина' if 'med' in tags else 'Оружие' if typ=='Weapon' else 'Снаряжение' if '.instrument.' in cl else 'Материалы' if typ=='Resource' or 'junk' in tags else 'Недвижимость' if 'RealEstate' in typ else 'Прочее')
 gun=typ=='Weapon'
 if not gun and not places.get(k):continue
 if k.startswith('consumable-item-junk'):cat='Хлам'
 if k.startswith('item-backpack'):cat='Рюкзаки'
 melee=v.get('slot')=='slot-melee'
 status='Выпадает' if places.get(k) else 'Вне дропа'
 if not places.get(k):
  if k=='weapon-knife':status='Стартовый'
  elif cases[k]:status='Кейс профиля'
  elif k in ['weapon-boar','weapon-crow','weapon-zombie-knife']:status='Служебное'
 if k=='weapon-knife':variants[k].insert(0,'Базовый нож выдаётся при старте. Варианты используют тот же ID.')
 if gun and isinstance(tree.get(skin.get('slot'),{}).get('for'),str) and tree[skin['slot']]['for'].startswith('blueprint-'):
  variants[k].append('Прежний источник · чертёж')
 ico=co.get('IconComponent') or dict(comps(skin)).get('IconComponent') or dict(comps(slot)).get('IconComponent',{});short=k.removeprefix('weapon-').removeprefix('instrument-')
 keys=[{'instrument-electro-guitar':'guitar-electro','weapon-rem7600':'rem7600-skin-default-a','consumable-beta':'item-medal-beta'}.get(k),ico.get('icon'),'icon-'+k,'icon-'+short,ico.get('icon-small'),'icon-item-'+short,'icon-special-'+short,short,'knife-'+short,'profile-badge-'+short,short+'-skin',short+'-skin-a',short+'-skin-default',short+'-body-skin','achievement-'+short]
 icon=next((i for i in keys if isinstance(i,str) and i in regions),None)
 if icon:
  page,*coords=regions[icon]
  if page not in images:images[page]='data:image/png;base64,'+base64.b64encode(pages[page]).decode()
 weight=dict(comps(slot) if typ=='Weapon' else comps(v)).get('RandomWeightComponent',{}).get('weight')
 rows.append(dict(id=k,name=name,cat=cat,kind=typ,tags=tags,weight=item.get('weight',0) if 'ItemComponent' in co else None,value=value,q='QualityComponent' in co,uses=v.get('uses') if typ=='DecayConsumableContent' else None,price={'freeplay-ru':1,'instrument-ext-st':5000}.get(k,100),place=list(dict.fromkeys(places[k])),active=bool(places[k]),status=status,badgeGoal=badgeGoals.get(k),legacy=legacy[k],melee=melee,cases=cases[k],variants=variants[k],random=weight,icon=regions.get(icon),badge=icon and icon.startswith(('profile-badge','achievement-')),part=icon and '-skin' in icon and not icon.startswith('icon-')))

# Relative pricing aid for the local catalogue only. Equal values share a mid-rank.
def rank(value, sample):
 return (sum(v<value for v in sample)+0.5*sample.count(value))/len(sample)

def metrics(x):
 a=S[x['id']]['primary']
 dmg=a['damage']
 cycle=60/a['fire-rate']
 if x['melee']:return (dmg,dmg/cycle)
 size=max(1,a.get('clipSize',1))
 reload=a.get('reloadTime',0)*(size if a.get('perBulletReload') else 1)
 output=dmg*size/(cycle*size+reload)
 return (output,dmg,a.get('accuracy',25),a.get('aimDistance',0),-a.get('recoil',0))

for melee,weights in [(False,(45,25,15,10,5)),(True,(50,50))]:
 group=[x for x in rows if x['cat']=='Оружие' and x['melee']==melee and x['status']!='Служебное']
 reference=[x for x in group if melee or x['active']]
 columns=list(zip(*(metrics(x) for x in reference)))
 def score(x):
  return sum(w*rank(v,col) for w,v,col in zip(weights,metrics(x),columns))
 scores=[score(x) for x in reference]
 for x in group:
  x['tier']=min(5,1+int(rank(score(x),scores)*5))
print('Тиры активных моделей',collections.Counter(x['tier'] for x in rows if x.get('tier') and x['active']))
print('active',sum(x['active'] for x in rows),'weapons',sum(x['active'] and x['cat']=='Оружие' for x in rows))
print('legacy',[(x['name'],x['legacy'],x['active']) for x in rows if x['legacy']])
print(len(rows),collections.Counter(x['cat'] for x in rows),sum(x['q'] for x in rows),len(images))
print('missing',len([x for x in rows if not x['icon']]),[x['id'] for x in rows if not x['icon']][:18])
print('names',[x['id'] for x in rows if x['name']==x['id'] or '_' in x['name']][:18])
print('uses',collections.Counter(str(x['uses']) for x in rows))
rules=json.loads((root/'src/core/src/main/resources/raid-prices.json').read_bytes())
for row in rows:
 if row['active']:
  row['rule']=rules[row['id']]
  row['price']=row['rule']['basePrice']
template=Path(__file__).with_name('price-editor.html')
if template.exists():
 data=json.dumps(dict(items=rows,images=images),ensure_ascii=False,separators=(',',':')).replace('</','<\\/')
 (root.parent/'Каталог цен.html').write_text(template.read_text('utf8').replace('__CATALOG__',data),'utf8')
