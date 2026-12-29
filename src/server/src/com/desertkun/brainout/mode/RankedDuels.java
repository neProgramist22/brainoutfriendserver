package com.desertkun.brainout.mode;

import com.desertkun.brainout.BrainOutServer;
import com.desertkun.brainout.Constants;
import com.desertkun.brainout.client.*;
import com.desertkun.brainout.components.*;
import com.desertkun.brainout.common.msg.server.*;
import com.desertkun.brainout.content.instrument.*;
import com.desertkun.brainout.content.bullet.Bullet;
import com.desertkun.brainout.content.consumable.impl.InstrumentConsumableItem;
import com.desertkun.brainout.data.Map;
import com.desertkun.brainout.data.active.*;
import com.desertkun.brainout.data.components.*;
import com.desertkun.brainout.data.consumable.*;
import com.desertkun.brainout.data.instrument.*;
import com.desertkun.brainout.utils.Traders;
import org.json.*;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;

/** All mutations happen on the server game thread. No client-reported hits, scores or times. */
public final class RankedDuels {
    private static final String[][] KITS={{"aswal","tt"},{"saiga","beretta"},{"m14","usp"}};
    private final ServerFreeRealization mode;
    private final Random rng=new Random();
    private final LinkedHashMap<String,PlayerClient> waiting=new LinkedHashMap<>();
    private final HashMap<String,Match> playing=new HashMap<>();
    private final HashMap<String,String> results=new HashMap<>();
    private final HashMap<String,JSONObject> ladder=new HashMap<>();
    private final ArrayList<Match> matches=new ArrayList<>();
    private boolean loaded;
    RankedDuels(ServerFreeRealization mode){this.mode=mode;}
    public static boolean arena(PlayerData p){
        return p!=null && p.getDimension()!=null && p.getDimension().startsWith("duel-");
    }
    private static long now(){return System.nanoTime()/1000000;}
    public boolean contains(PlayerClient c){return playing.containsKey(c.getAccount());}
    private static boolean eligible(PlayerClient c){
        return c!=null && c.isConnected() && Traders.near(c.getPlayerData())==3;
    }
    private void load() {
        if(loaded)return;
        try(DirectoryStream<Path> dirs=Files.newDirectoryStream(Paths.get("accounts"))){
            for(Path dir:dirs){
                Path file=dir.resolve("ranked.json");
                if(Files.isRegularFile(file))ladder.put(dir.getFileName().toString(),
                    new JSONObject(new String(Files.readAllBytes(file),StandardCharsets.UTF_8)));
            }
            loaded=true;
        }catch(Exception e){throw new IllegalStateException("Cannot load rating",e);}
    }
    private JSONObject rating(PlayerClient c){
        return ladder.computeIfAbsent(c.getAccount(),k->new JSONObject().put("mmr",1000)
            .put("wins",0).put("losses",0)).put("name",c.getName());
    }
    static int rank(int mmr){return Math.min(68,Math.max(1,6+Math.floorDiv(mmr-1000,100)));}
    private JSONObject summary(JSONObject row){
        int score=row.getInt("mmr");
        return new JSONObject(row.toString()).put("level",rank(score));
    }
    private void settle(Fighter f,int change){
        JSONObject row=ladder.get(f.login);
        int score=Math.max(0,row.getInt("mmr")+change);
        String field=change>0?"wins":"losses";
        row.put(field,row.optInt(field)+1).put("mmr",score);
        Path dir=Paths.get("accounts",f.login);
        try{
            Path tmp=Files.createTempFile(dir,"ranked-",".tmp");
            try{
                Files.write(tmp,row.toString().getBytes(StandardCharsets.UTF_8));
                Files.move(tmp,dir.resolve("ranked.json"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }finally{Files.deleteIfExists(tmp);}
        }catch(java.io.IOException e){e.printStackTrace();}
        String message=(change>0?"Победа  +":"Поражение  ")+change+" MMR";
        if(f.client!=null && change>0){
            com.desertkun.brainout.online.ClientProfile p=f.client.getProfile();
            int peak=Math.max(6,p.getInt("ranked-peak",6));
            if(rank(score)>peak){
                int bonus=(rank(score)-peak)*5000;
                p.economy.put("rub",new BigDecimal(p.economy.optString("rub","0")).add(BigDecimal.valueOf(bonus)).toPlainString());
                p.setInt("ranked-peak",rank(score));p.setDirty();
                message+="   +"+bonus+" руб.";
            }
        }
        results.put(f.login,message);
    }
    public void request(PlayerClient c,JSONObject a,int id,PlayerHandlers.ClientRequest callback){
        String op=a.optString("op","state"),login=c.getAccount();
        if(login==null || !login.matches("[a-z][a-z0-9_-]{0,23}") || c.getProfile()==null){
            callback.error(id,"Нет профиля");return;
        }
        load();
        Match m=playing.get(login);
        boolean near=eligible(c);
        if(m==null && !near && !results.containsKey(login) && !"cancel".equals(op)){
            waiting.remove(login);callback.error(id,"Подойди к офицеру");return;
        }
        JSONObject info=summary(rating(c));
        if(m!=null){
            Fighter me=m.side(login);
            if(me.client!=c){callback.error(id,"Восстановление соединения");return;}
            if("kit".equals(op) && m.selecting && !m.paused() && a.optInt("round",-1)==m.round){
                int kit=a.optInt("kit",-1);
                if(kit>=0 && kit<KITS.length)me.kit=kit;
            }
            if("leave".equals(op))m.end(m.other(me),true);
            else m.describe(me,info);
        }else if("join".equals(op)&&near){
            results.remove(login);waiting.put(login,c);
        }else if("cancel".equals(op))waiting.remove(login);
        if(!playing.containsKey(login)){
            info=summary(rating(c)).put("phase",waiting.containsKey(login)?"queue":"lobby")
                .put("result",results.getOrDefault(login,""));
            if("board".equals(op)){
                ArrayList<JSONObject> rows=new ArrayList<>(ladder.values());
                rows.sort(Comparator.comparingInt((JSONObject r)->r.getInt("mmr")).reversed());
                JSONArray board=new JSONArray();
                for(JSONObject row:rows)board.put(summary(row));
                info.put("board",board);
            }
        }
        callback.success(id,info);
    }
    public void disconnect(PlayerClient c){
        waiting.remove(c.getAccount(),c);
        Match m=playing.get(c.getAccount());
        if(m!=null && m.side(c.getAccount()).client==c)m.lost(m.side(c.getAccount()));
    }
    // A re-established TCP connection alone does not mean the map has loaded.
    public void ready(PlayerClient c){
        Match m=playing.get(c.getAccount());
        if(m==null)return;
        Fighter f=m.side(c.getAccount());
        if(f.client==null && f.until>now() && c.getPlayerData()!=null &&
            (c.getPlayerData()==f.body || "intro".equals(c.getPlayerData().getDimension())))f.returning=c;
    }
    public boolean down(PlayerData body){
        for(Match m:matches)for(Fighter f:m.team)if(f.body==body){
            if(!m.selecting && !m.paused()){
                f.dead=true;
                if(f.client!=null)f.client.enablePlayer(false);
            }
            return true;
        }
        return false;
    }
    public void tick(){
        waiting.values().removeIf(c->!eligible(c));
        for(Match m:new ArrayList<>(matches)){
            try{m.update();}catch(RuntimeException ex){ex.printStackTrace();m.end(null,false);}
        }
        if(waiting.size()<2)return;
        List<String> free=new ArrayList<>();
        for(int i=1;i<=4;i++)if(Map.Get("duel-"+i)!=null)free.add("duel-"+i);
        for(Match m:matches)free.remove(m.dim);
        while(!free.isEmpty() && waiting.size()>=2){
            Iterator<PlayerClient> q=waiting.values().iterator();
            PlayerClient a=q.next();q.remove();PlayerClient b=q.next();q.remove();
            Match m=new Match(free.remove(rng.nextInt(free.size())),a,b);
            matches.add(m);
            for(Fighter f:m.team)playing.put(f.login,m);
            try{m.select();}catch(RuntimeException e){e.printStackTrace();m.end(null,false);}
        }
    }

    private final class Fighter {
        final String login;
        PlayerClient client,returning;
        PlayerData body;
        ConsumableContainer saved;
        ConsumableRecord selected;
        float oldHp;
        int kit=-1,wins,inventoryVersion;
        boolean dead;
        long until;
        Fighter(PlayerClient c){login=c.getAccount();client=c;}
        HealthComponentData hp(){return body.getComponentWithSubclass(HealthComponentData.class);}
        PlayerOwnerComponent owner(){return body.getComponent(PlayerOwnerComponent.class);}
        void enter(String dim,SpawnPointData point){
            if(body!=client.getPlayerData()){
                if(saved!=null)saved.release();
                body=client.getPlayerData();
                oldHp=hp().getHealth();
                selected=owner().getCurrentInstrumentRecord();
                saved=owner().getConsumableContainer();
                mode.snapshotFriendsInventory(client,saved);
            }
            client.enablePlayer(false);
            client.moveTo(dim,point.getX(),point.getY());
            if(owner().getConsumableContainer()!=saved)discardKit();
            ConsumableContainer temp=ConsumableContainer.forArena(body,++inventoryVersion);
            owner().exchangeContainer(temp);
            temp.init();
            body.syncSkills(null);
            hp().setHealth(150);hp().setImmortalTime(20);hp().updated(body);
            dead=false;kit=-1;
            sync(null);
        }
        void sync(ConsumableRecord current){
            PlayerOwnerComponent o=owner();
            o.setCurrentInstrument(current);
            PlayerRemoteComponent remote=body.getComponent(PlayerRemoteComponent.class);
            if(remote!=null){
                remote.setCurrentInstrument(o.getCurrentInstrument());
                remote.setHookedInstrument(o.getHookedInstrument());
            }
            body.getComponentWithSubclass(ServerPlayerControllerComponentData.class).updateAttachments();
            o.updated(body);client.sendConsumable();
            if(current!=null)client.sendTCP(new ServerSelectInstrumentMsg(current));
            BrainOutServer.Controller.getClients().sendTCP(new RemoteUpdateInstrumentMsg(body,o.getCurrentInstrument(),o.getHookedInstrument()));
        }
        ConsumableRecord weapon(String id){
            Weapon gun=BrainOutServer.ContentMgr.get("weapon-"+id,Weapon.class);
            WeaponData wd=gun.getData(body.getDimension());
            wd.setOwner(body);wd.setSkin(gun.getDefaultSkin());
            body.getComponentWithSubclass(ServerPlayerControllerComponentData.class).applyPreferredWeaponSkin(wd);
            ConsumableContainer inv=owner().getConsumableContainer();
            ConsumableRecord record=new ConsumableRecord(new InstrumentConsumableItem(wd,body.getDimension()),1,inv.newId());
            inv.addRecord(record);
            ServerWeaponComponentData.Slot slot=wd.getComponent(ServerWeaponComponentData.class).getSlot(Constants.Properties.SLOT_PRIMARY);
            int size=slot.getClipSize();
            if(slot.isDetached()){slot.setMagazine(0,size,100);slot.attach(0);}
            slot.setRounds(size,100);slot.setChambered(1,100);
            if(slot.hasMagazineManagement()){
                slot.getMagazines().clear();
                slot.setMagazine(1,size,100);slot.setMagazine(2,size,100);
            }else{
                Bullet ammo=BrainOutServer.ContentMgr.get(gun.getPrimaryProperties().getBullet(),Bullet.class);
                inv.putConsumable(2*size,ammo.acquireConsumableItem());
            }
            slot.updateWeapon(true);
            return record;
        }
        void discardKit(){
            // Releasing weapons unloads loose cartridges into the currently attached container.
            owner().setCurrentInstrument(null);
            owner().getConsumableContainer().release();
        }
        void arm(){
            if(kit<0)kit=rng.nextInt(KITS.length);
            ConsumableRecord primary=weapon(KITS[kit][0]);
            weapon(KITS[kit][1]);
            ConsumableContainer inv=owner().getConsumableContainer();
            String meleeId=client.getProfile().getSelection("friends-melee");
            InstrumentSkin skin=meleeId==null?null:BrainOutServer.ContentMgr.get(meleeId,InstrumentSkin.class);
            if(InstrumentSkin.localMelee(skin) && client.getProfile().hasItem(skin)){
                InstrumentData knife=skin.getSlotItem().getInstrument().getData(body.getDimension());
                knife.setSkin(skin);inv.putConsumable(1,new InstrumentConsumableItem(knife,body.getDimension()));
            }else mode.give(inv,body.getDimension(),"weapon-knife",1);
            mode.give(inv,body.getDimension(),"item-armor-vest-fp",1);
            mode.give(inv,body.getDimension(),"item-helmet-pasgt-fp",1);
            sync(primary);hp().setImmortalTime(0);client.enablePlayer(true);
        }
        void restore(){
            if(saved==null)return;
            if(body==null || client==null || body!=client.getPlayerData()){
                saved.release();saved=null;
                return;
            }
            if(owner().getConsumableContainer()!=saved)discardKit();
            owner().exchangeContainer(saved);
            saved=null;
            client.moveTo("intro",Traders.x(3),66f);
            hp().skillMaximum(0);body.syncSkills(client.getProfile());
            hp().setHealth(Math.min(oldHp,hp().getInitHealth()));hp().setImmortalTime(0);hp().updated(body);
            sync(selected);client.enablePlayer(true);

        }
    }
    private final class Match {
        final String dim;
        final Fighter[] team;
        final List<SpawnPointData[]> pairs=new ArrayList<>();
        final List<PlayerData> horde=new ArrayList<>();
        SpawnPointData[] starts;
        int round;
        long deadline,nextWave;
        boolean selecting;
        String note="";
        Match(String dim,PlayerClient a,PlayerClient b){
            this.dim=dim;team=new Fighter[]{new Fighter(a),new Fighter(b)};
            List<SpawnPointData> points=new ArrayList<>();
            for(ActiveData act:Map.Get(dim).getActives().values())
                if(act instanceof SpawnPointData)points.add((SpawnPointData)act);
            for(SpawnPointData x:points)for(SpawnPointData y:points)
                if(x.getX()<y.getX() && Math.abs(x.getY()-y.getY())<1)pairs.add(new SpawnPointData[]{x,y});
            Collections.shuffle(pairs,rng);
        }
        Fighter side(String login){return team[0].login.equals(login)?team[0]:team[1];}
        Fighter other(Fighter f){return team[0]==f?team[1]:team[0];}
        boolean paused(){return team[0].client==null || team[1].client==null;}
        void clearBots(){
            for(PlayerData bot:horde)if(bot.getMap()!=null && bot.isAlive())bot.getMap().removeActive(bot,true,true,false);
            horde.clear();
        }
        void select(){
            clearBots();
            starts=pairs.get(round%pairs.size());
            if(round%2==1)starts=new SpawnPointData[]{starts[1],starts[0]};
            round++;selecting=true;deadline=now()+15000;
            for(int i=0;i<2;i++)team[i].enter(dim,starts[i]);
        }
        void describe(Fighter f,JSONObject out){
            Fighter enemy=other(f);
            out.put("phase",paused()?"pause":selecting?"select":nextWave>0?"extra":"fight")
                .put("round",round).put("arena",dim).put("kit",f.kit).put("note",note)
                .put("enemy",ladder.get(enemy.login).optString("name")).put("mine",f.wins).put("theirs",enemy.wins)
                .put("time",Math.max(0,((paused()?enemy.until:nextWave>0?nextWave:deadline)-now()+999)/1000));
        }
        void lost(Fighter f){
            f.client=null;f.returning=null;f.until=now()+60000;
            clearBots();
            for(Fighter x:team)if(x.client!=null){
                x.client.enablePlayer(false);x.hp().setImmortalTime(65);
            }
        }
        void update(){
            long t=now();
            for(Fighter f:team)if(f.client!=null && (!f.client.isConnected() || f.body!=f.client.getPlayerData()))lost(f);
            if(paused()){
                for(Fighter f:team)if(f.client==null){
                    if(t>=f.until){end(other(f).client==null?null:other(f),true);return;}
                    if(f.returning!=null && f.returning.isConnected() && f.returning.getPlayerData()!=null){
                        f.client=f.returning;
                        f.returning=null;
                    }
                }
                if(!paused()){note="Соперник вернулся. Переигровка";select();}
                return;
            }
            if(selecting){
                if(t<deadline)return;
                for(Fighter f:team)f.arm();
                selecting=false;deadline=t+90000;nextWave=0;return;
            }
            for(Fighter f:team)if(f.hp().getHealth()<=0)f.dead=true;
            if(team[0].dead || team[1].dead){
                if(team[0].dead && team[1].dead)note="Обоюдная гибель. Переигровка";
                else{
                    Fighter win=team[0].dead?team[1]:team[0];
                    if(++win.wins==2){end(win,false);return;}
                    note="Раунд выиграл "+win.client.getName();
                }
                select();return;
            }
            if(t>=deadline && t>=nextWave){
                horde.removeIf(z->!z.isAlive() || z.getMap()==null);
                nextWave=t+5000;
                for(SpawnPointData p:starts)horde.add(mode.spawnRaider(Map.Get(dim),p.getX(),p.getY(),false));
            }
        }
        void end(Fighter winner,boolean abandoned){
            if(!matches.remove(this))return;
            clearBots();
            for(Fighter f:team){
                playing.remove(f.login);
                if(winner!=null)settle(f,f==winner?25:abandoned?-35:-20);
                else results.put(f.login,"Матч отменён");
                f.restore();
            }
        }
    }
}
