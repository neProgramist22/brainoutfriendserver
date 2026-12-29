package com.desertkun.brainout.client;

import com.desertkun.brainout.*;
import com.desertkun.brainout.online.ClientProfile;
import com.desertkun.brainout.data.active.*;
import com.desertkun.brainout.data.consumable.*;
import com.desertkun.brainout.content.consumable.impl.InstrumentConsumableItem;
import com.desertkun.brainout.components.PlayerOwnerComponent;
import com.desertkun.brainout.common.msg.server.StatUpdatedMsg;
import java.math.BigDecimal;
import org.json.JSONObject;
import static com.desertkun.brainout.utils.FriendSkills.*;

public final class SkillService {
    private final PlayerClient client;
    private static final String VERSION="friends-progression-v1";
    private static final BigDecimal RESET=new BigDecimal("20000");
    public boolean bank,lift,selfRescue,nightDone;
    private int nightKills;
    private long night=Long.MIN_VALUE;
    private int revision;
    public SkillService(PlayerClient c){client=c;}
    public void login(){
        ClientProfile p=client.getProfile();
        if(BrainOut.OnlineEnabled()||p==null)return;
        if(p.getInt(VERSION,0)>0){
            if(!validBuild(p)){
                // Preserve achievements and refund all earned points for a malformed build.
                for(int i=0;i<KEYS.length;i++)p.setInt(key(i),0);
                p.setDirty();
            }
            p.setInt("skillpts",available(p));
            return;
        }
        // Leave weapon statistics, inventory, appearance and wallet intact.
        BrainOutServer.ContentMgr.queryContentGen(com.desertkun.brainout.content.Achievement.class,a->{
            p.getItems().remove(a.getID());
        });
        for(int i=0;i<KEYS.length;i++)p.setInt(key(i),0);
        for(int i=0;i<GOALS.length;i++)p.setInt(goal(i),0);
        p.setInt("friends-rescue-count",0);
        p.setInt("skillpts",0);
        p.setInt(VERSION,1);
        p.setDirty();
    }
    private void update(String field,int value){
        client.getProfile().setInt(field,value);
        client.sendTCP(new StatUpdatedMsg(field,value));
    }
    public void add(int i,int delta){
        if(com.desertkun.brainout.mode.RankedDuels.arena(client.getPlayerData()))return;
        ClientProfile p=client.getProfile();
        if(BrainOut.OnlineEnabled()||p==null||i<0||i>=TARGET.length||delta<=0||p.getInt(VERSION,0)==0)return;
        int old=p.getInt(goal(i),0);
        if(old>=TARGET[i])return;
        int n=old+Math.min(delta,TARGET[i]-old);
        update(goal(i),n);
        if(n==TARGET[i]){
            update("skillpts",available(p));
            if(i!=23 || p.getInt("friends-rescue-count",0)>=3) announce(i);
        }
        p.setDirty();
    }
    private void announce(int i){
        com.desertkun.brainout.common.enums.data.ContentND content=new com.desertkun.brainout.common.enums.data.ContentND();
        content.id=goal(i);
        client.notify(com.desertkun.brainout.common.enums.NotifyAward.ownable,1,
            com.desertkun.brainout.common.enums.NotifyReason.unlockedOwnable,
            com.desertkun.brainout.common.enums.NotifyMethod.message,content,true);
    }
    public void rescued(String who){
        add(10,1);
        ClientProfile p=client.getProfile();
        if(p==null||who==null||BrainOut.OnlineEnabled())return;
        String id="friends-helped-"+who;
        if(p.getInt(id,0)==0&&p.getInt("friends-rescue-count",0)<3){
            p.setInt(id,1);
            update("friends-rescue-count",p.getInt("friends-rescue-count",0)+1);
            if(p.getInt("friends-rescue-count",0)==3 && p.getInt(goal(23),0)>=TARGET[23]) announce(23);
            update("skillpts",available(p));
            p.setDirty();
        }
        add(23,1);
    }
    public void skin(String id){
        ClientProfile p=client.getProfile();
        if(BrainOut.OnlineEnabled()||p==null||p.getInt("friends-found-"+id,0)>0||p.getInt(goal(19),0)>=5)return;
        p.setInt("friends-found-"+id,1);add(19,1);
    }
    public void clearRaid(){
        bank=lift=selfRescue=nightDone=false;
        nightKills=0;
    }
    public void exit(PlayerData body){
        add(0,1);
        if(selfRescue)add(11,1);
        if(lift)add(21,1);
        if(nightDone)add(22,1);
        PlayerOwnerComponent owner=body.getComponent(PlayerOwnerComponent.class);
        if(owner!=null)for(ConsumableRecord r:owner.getConsumableContainer().getData().values()){
            String id=r.getItem().getContent().getID();
            if("freeplay-dog-tags".equals(id))add(9,r.getAmount());
            if("instrument-ext-st".equals(id))add(14,1);
            if(bank&&"weapon-desert".equals(id)&&r.getItem() instanceof InstrumentConsumableItem){
                com.desertkun.brainout.content.Content skin=((InstrumentConsumableItem)r.getItem()).getInstrumentData().getInfo().skin;
                if(skin!=null&&"skin-weapon-desert-gold".equals(skin.getID()))add(20,1);
            }
        }
        clearRaid();
    }
    public void kill(ActiveData victim,Client target,com.desertkun.brainout.data.instrument.InstrumentInfo info){
        if(victim==null||victim.getMap()==null||victim.getMap().isSafeMap()||target==client||BrainOut.OnlineEnabled())return;
        com.desertkun.brainout.components.ServerFreePartnerBotComponent group=victim.getComponent(com.desertkun.brainout.components.ServerFreePartnerBotComponent.class);
        if(com.desertkun.brainout.mode.freeplay.TaskPatrol.member(group)){
            add(25,1);
            return;
        }
        String type=victim.getCreator().getID();
        if(type.contains("zombie")){
            add(12,1);
            Object mode=BrainOutServer.Controller.getGameMode().getRealization();
            if(mode instanceof com.desertkun.brainout.mode.ServerFreeRealization){
                long n=((com.desertkun.brainout.mode.ServerFreeRealization)mode).skillNight();
                if(n!=night){night=n;nightKills=0;}
                if(n>=0 && ++nightKills>=5)nightDone=true;
            }
        }else if(type.equals("player-crow") && victim instanceof PlayerData && ((PlayerData)victim).crowDiving)add(13,1);
        else if(target instanceof PlayerClient&&info!=null&&info.instrument!=null){
            String id=info.instrument.getID();
            String slot=info.instrument.getSlot()==null?"":info.instrument.getSlot().getID();
            if("slot-melee".equals(slot))add(3,1);
            else if(id.contains("grenade")||id.contains("rgd")||id.contains("f1-gr"))add(5,1);
            else if("slot-primary".equals(slot))add(4,1);
        }
    }
    public void request(JSONObject args,int id,PlayerHandlers.ClientRequest request){
        PlayerData body=client.getPlayerData();
        ClientProfile p=client.getProfile();
        String op=args.optString("op","read");
        if(p==null||body==null||body.getMap()==null||!body.getMap().isSafeMap()||
           (!"read".equals(op)&&!near(body))){
            request.error(id,"Подойди к инструктору");return;
        }
        if(!"read".equals(op)){
            if(args.optInt("revision",-1)!=revision){request.error(id,"Обнови меню");return;}
            if("buy".equals(op)){
                int i=args.optInt("skill",-1);
                if(!open(p,i)||level(p,i)>=COST[i].length||spent(p)+COST[i][level(p,i)]>earned(p)){
                    request.error(id,"Навык недоступен");return;
                }
                update(key(i),level(p,i)+1);
            }else if("reset".equals(op)){
                BigDecimal rub;
                try{rub=new BigDecimal(p.economy.optString("rub",String.valueOf(p.getInt("ru",0))));}
                catch(NumberFormatException badBalance){request.error(id,"Ошибка баланса");return;}
                if(spent(p)==0||rub.compareTo(RESET)<0){request.error(id,"Нет прокачки или недостаточно рублей");return;}
                p.economy.put("rub",rub.subtract(RESET).toPlainString());
                for(int i=0;i<KEYS.length;i++)update(key(i),0);
            }else{request.error(id,"Неизвестная операция");return;}
            revision++;
            body.syncSkills(p);
            update("skillpts",available(p));
            p.setDirty();
            p.flush();
        }
        JSONObject result=new JSONObject().put("revision",revision).put("rub",p.economy.optString("rub",String.valueOf(p.getInt("ru",0))));
        for(int i=0;i<KEYS.length;i++)result.put(key(i),level(p,i));
        for(int i=0;i<GOALS.length;i++)result.put(goal(i),p.getInt(goal(i),0));
        result.put("friends-rescue-count",p.getInt("friends-rescue-count",0));
        request.success(id,result);
    }
}
