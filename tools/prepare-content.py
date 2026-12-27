"""Prepare unpacked staging copies before manifest generation and signing.

Usage: python tools/prepare-content.py player/client/packages server/server/packages
"""
import json
import runpy
import sys
import zipfile
from pathlib import Path
from tempfile import NamedTemporaryFile


def patch(path, key, change):
    with zipfile.ZipFile(path) as source:
        original = json.loads(source.read(key))
        before = json.dumps(original)
        change(original)
        if json.dumps(original) == before:
            return
        with NamedTemporaryFile(dir=path.parent, delete=False) as handle:
            tmp = Path(handle.name)
            with zipfile.ZipFile(handle, "w") as out:
                for info in source.infolist():
                    data = source.read(info)
                    if info.filename == key:
                        data = json.dumps(original, ensure_ascii=False, separators=(",", ":")).encode()
                    out.writestr(info, data)
    try:
        tmp.replace(path)
    finally:
        tmp.unlink(missing_ok=True)


def documents(db):
    from copy import deepcopy
    items=db['content']
    doc=deepcopy(items['freeplay-passport-1'])
    doc.update(name='ITEM_SECRET_DOCS',description='ITEM_SECRET_DOCS_DESC',stacks=False)
    doc['components']=[c for c in doc['components'] if not c['class'].endswith('CampFireFuelComponent')]
    items['friends-documents']=doc


def translate(data):
    data['data']['ITEM_KEYS_GARAGE']['RU']='Ключ от инвентаря'
    data['data']['ITEM_SECRET_DOCS']={'RU':'Секретные документы'}
    data['data']['ITEM_SECRET_DOCS_DESC']={'RU':'Закрытые материалы. Можно дорого продать.'}
    def add(prefix,keys,values):
        for k,v in zip(keys.split(),values.split('|'),strict=True):
            data['data'].setdefault(prefix+k,{}).setdefault('RU',v)
    add('ACHIEVEMENT_','CROSSBOW OTS141A RSASS SCORPION_EVO SV98','Арбалет|ОЦ-14-1А|RSASS|Скорпион EVO|СВ-98')
    add('ITEM_MASK_','ALIEN BEAR BRAINOUT CHAINSAW CONE DESERTKUN HORSE IMP JASON MYERS PACKMEN PENNY PUMPKIN SCREAM SCUBA SHARK SNOWMAN SUN TRICKSTER V ZOMBIE','Чужой|Медведь|Брейнаут|Бензопила|Конус|Дезерткун|Лошадь|Бес|Джейсон|Майерс|Пакмен|Пенни|Тыква|Крик|Маска для ныряния|Акула|Снеговик|Солнце|Трикстер|Аноним|Зомби')
    add('ITEM_','BG_BIO BG_SPRITE BULLET_EXPLOSIVE CHIP_RECEIVER CHIP_SPAWNER HE HE_SMALL MRE PLAYER_ANON PLAYER_DEFAULT PLAYER_FAST PLAYER_SILENT PLAYER_SKIN_BOT SKIN_CROW SPECIAL_AMMOBOX SPECIAL_C4_DETONATOR SPECIAL_CHIP UPGRADE_FOLDED_BUTT UPGRADE_SCOPE_LEUPOLD','Биологическая опасность|Фон|Разрывной патрон|Приёмник чипов|Источник чипов|Осколочная граната|Малая осколочная граната|Сухпаёк|Аноним|Стандартный|Быстрый|Бесшумный|Бот|Ворон|Ящик боеприпасов|Детонатор C4|Чип|Складной приклад|Прицел Leupold')
    add('ITEM_WEAP_','AAC_TOY AGRAM_EVIL AGRAM_EVO AUGPARA_HYSTERIA BUTCHER CROW M72LAW_DECOR M82_SLIME MG34_WITCHCRAFT','AAC «Игрушка»|Аграм «Зло»|Аграм «Эволюция»|AUG Para «Истерия»|Мясник|Ворон|M72 LAW «Декор»|M82 «Слизь»|MG34 «Колдовство»')
    add('','ACTIVE_CONDITIONING CASE_AK12 SLOT_PLAYER_SKIN UNIQUE_BAG_2CH','Выносливость|Кейс АК-12|Облик персонажа|Рюкзак «Двач»')
    add('','CASE_AK12_DESC ITEM_UPGRADE_SCOPE_LEUPOLD_DESC ITEM_UPGRADE_FOLDED_BUTT_DESC EXTENDED_STORAGE_DESC ITEM_CANNED_MRE_DESC ITEM_SPECIAL_MASK_DESC','Кейс с наградами АК-12|Оптический прицел Leupold|Складной приклад|Увеличивает вместимость склада|Индивидуальный рацион питания|Меняет внешний вид персонажа')
def adjust_zombies(db):
    for index in range(1,6):
        states=db['content'][f'player-zombie-{index}']['states']
        states['normal']['speed']['x']=4.0
        states['run']['speed']['x']=8.0


def remove_paint_spawn(db):
    items = db['content']['freeplay-items-spawm']['items']
    items[:] = [row for row in items if row.get('item') not in ('consumable-item-paint','freeplay-keys-rfid')]


def prepare(client,server):
    builders = [runpy.run_path(str(Path(__file__).with_name(name)))["build"]
                for name in ("prepare-medical.py", "prepare-traders.py")]
    for folder in (client,server):
        base = folder / "base.zip"
        for build in builders:
            with NamedTemporaryFile(dir=folder, delete=False) as handle:
                tmp = Path(handle.name)
            try:
                build(base, tmp)
                tmp.replace(base)
            finally:
                tmp.unlink(missing_ok=True)
        patch(base,'content.json',documents)
        patch(folder/'halloween.zip','content.json',adjust_zombies)
        patch(folder/'freeplay.zip','content.json',remove_paint_spawn)
    patch(client/'base.zip','data/texts.json',translate)
    with zipfile.ZipFile(client/'freeplay.zip') as z:
        items=json.loads(z.read('content.json'))['content']
    clothes={key:items[key] for key in ('friends-hazmat-suit','friends-winter-jacket')}
    for suit in clothes.values():
        suit['components']=[c for c in suit['components'] if c.get('tag')!='client']
    patch(server/'freeplay.zip','content.json',lambda d:d['content'].update(clothes))
if __name__=='__main__':
    prepare(*map(Path,sys.argv[1:]))


