"""Prepare unpacked staging copies before manifest generation and signing.

Usage: python tools/prepare-content.py player/client/packages server/server/packages
"""
import json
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


def translate(data):
    def add(prefix,keys,values):
        for k,v in zip(keys.split(),values.split('|'),strict=True):
            data['data'].setdefault(prefix+k,{}).setdefault('RU',v)
    add('ACHIEVEMENT_','CROSSBOW OTS141A RSASS SCORPION_EVO SV98','Арбалет|ОЦ-14-1А|RSASS|Скорпион EVO|СВ-98')
    add('ITEM_MASK_','ALIEN BEAR BRAINOUT CHAINSAW CONE DESERTKUN HORSE IMP JASON MYERS PACKMEN PENNY PUMPKIN SCREAM SCUBA SHARK SNOWMAN SUN TRICKSTER V ZOMBIE','Чужой|Медведь|Брейнаут|Бензопила|Конус|Дезерткун|Лошадь|Бес|Джейсон|Майерс|Пакмен|Пенни|Тыква|Крик|Маска для ныряния|Акула|Снеговик|Солнце|Трикстер|Аноним|Зомби')
    add('ITEM_','BG_BIO BG_SPRITE BULLET_EXPLOSIVE CHIP_RECEIVER CHIP_SPAWNER HE HE_SMALL MRE PLAYER_ANON PLAYER_DEFAULT PLAYER_FAST PLAYER_SILENT PLAYER_SKIN_BOT SKIN_CROW SPECIAL_AMMOBOX SPECIAL_C4_DETONATOR SPECIAL_CHIP UPGRADE_FOLDED_BUTT UPGRADE_SCOPE_LEUPOLD','Биологическая опасность|Фон|Разрывной патрон|Приёмник чипов|Источник чипов|Осколочная граната|Малая осколочная граната|Сухпаёк|Аноним|Стандартный|Быстрый|Бесшумный|Бот|Ворон|Ящик боеприпасов|Детонатор C4|Чип|Складной приклад|Прицел Leupold')
    add('ITEM_WEAP_','AAC_TOY AGRAM_EVIL AGRAM_EVO AUGPARA_HYSTERIA BUTCHER CROW M72LAW_DECOR M82_SLIME MG34_WITCHCRAFT','AAC «Игрушка»|Аграм «Зло»|Аграм «Эволюция»|AUG Para «Истерия»|Мясник|Ворон|M72 LAW «Декор»|M82 «Слизь»|MG34 «Колдовство»')
    add('','ACTIVE_CONDITIONING CASE_AK12 SLOT_PLAYER_SKIN UNIQUE_BAG_2CH','Выносливость|Кейс АК-12|Облик персонажа|Рюкзак «Двач»')
    add('','CASE_AK12_DESC ITEM_UPGRADE_SCOPE_LEUPOLD_DESC ITEM_UPGRADE_FOLDED_BUTT_DESC EXTENDED_STORAGE_DESC ITEM_CANNED_MRE_DESC ITEM_SPECIAL_MASK_DESC','Кейс с наградами АК-12|Оптический прицел Leupold|Складной приклад|Увеличивает вместимость склада|Индивидуальный рацион питания|Меняет внешний вид персонажа')
def prepare(client,server):
    patch(client/'base.zip','data/texts.json',translate)
    with zipfile.ZipFile(client/'freeplay.zip') as z:
        suit=json.loads(z.read('content.json'))['content']['friends-hazmat-suit']
    suit['components']=[c for c in suit['components'] if c.get('tag')!='client']
    patch(server/'freeplay.zip','content.json',lambda d:d['content'].update({'friends-hazmat-suit':suit}))
if __name__=='__main__':
    prepare(*map(Path,sys.argv[1:]))


