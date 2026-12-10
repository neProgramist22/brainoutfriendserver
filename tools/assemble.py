import shutil
import zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]

def assemble(game):
    def copy(src,dst):
        dst.parent.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(src,dst)
    player,host=ROOT/'player',ROOT/'server'
    for dest in (player,host):
        shutil.copytree(game/'runtime',dest/'runtime',dirs_exist_ok=True)
        copy(game/'LICENSE',dest/'LICENSE')
    for f in (ROOT/'bootstrap').iterdir():
        if f.is_file() and f.suffix!='.java':
            copy(f,player/f.name)
    copy(game/'client/brainout-desktop.jar',player/'client/brainout-desktop.jar')
    for f in (game/'client/packages').glob('*.zip'):
        copy(f,player/'client/packages'/f.name)
    for name in ('Start-Server.cmd','Stop-Server.cmd','Create-Account.cmd'):
        copy(game/name,host/name)
    for name in ('brainout-server.jar','CreateAccount.java','new-player.json','default-profile.json','freeplay-bots.json','freeplay-dropoff.json','freeplay-maps.shuffle','greetings-default.xml','server-free.json','server-settings.json','zombie-set.json','maps-set.json'):
        copy(game/'server'/name,host/'server'/name)
    for folder,pattern in [('maps','*.map'),('packages','*.zip')]:
        for f in (game/'server'/folder).glob(pattern):
            copy(f,host/'server'/folder/f.name)
    with zipfile.ZipFile(ROOT/'BrainOut-Update-Windows.zip','w',zipfile.ZIP_DEFLATED) as z:
        for f in (ROOT/'bootstrap').iterdir():
            if f.suffix!='.java': z.write(f,f.name)
