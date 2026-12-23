package com.desertkun.brainout.client;

import com.desertkun.brainout.BrainOut;
import com.desertkun.brainout.components.PlayerOwnerComponent;
import com.desertkun.brainout.common.msg.server.StatUpdatedMsg;
import com.desertkun.brainout.content.components.ItemComponent;
import com.desertkun.brainout.content.consumable.ConsumableContent;
import com.desertkun.brainout.data.active.PlayerData;
import com.desertkun.brainout.data.consumable.ConsumableContainer;
import com.desertkun.brainout.online.ClientProfile;
import com.desertkun.brainout.utils.Traders;
import org.json.JSONObject;
import java.math.BigDecimal;
import java.util.UUID;

public final class TraderService {
    private static String hint;
    private final PlayerClient client;
    private String ticket;
    private int shop, sentCycle=-1;
    private PlayerData customer;

    public TraderService(PlayerClient client){this.client=client;}

    public static void rotate(String code){
        int hidden=com.badlogic.gdx.math.MathUtils.random(3);
        hint=code.substring(0,hidden)+"?"+code.substring(hidden+1);
        // Keep the cycle exactly representable in StatUpdatedMsg.
        int next;
        do { next=com.badlogic.gdx.math.MathUtils.random(1,16777215); } while(next==Traders.cycle);
        Traders.cycle=next;
    }

    void sync(PlayerData p){
        if(p!=customer || (ticket!=null && Traders.near(p)!=shop)){ticket=null;customer=null;}
        if(sentCycle!=Traders.cycle){
            sentCycle=Traders.cycle;
            client.sendTCP(new StatUpdatedMsg("friends-note-cycle",sentCycle));
        }
    }

    public void request(JSONObject args,int id,PlayerHandlers.ClientRequest reply){
        PlayerData p=client.getPlayerData();
        ClientProfile profile=client.getProfile();
        int near=Traders.near(p);
        if(near<1 || profile==null || near!=args.optInt("shop",-1)){
            reply.error(id,"Подойди к продавцу");return;
        }
        BigDecimal rub;
        try {rub=new BigDecimal(profile.economy.optString("rub",String.valueOf(profile.getInt("ru",0))));}
        catch(NumberFormatException e){reply.error(id,"Ошибка баланса");return;}
        String op=args.optString("op","");
        if("buy".equals(op)){
            int index=args.optInt("item",-1);
            if(ticket==null || !ticket.equals(args.optString("ticket","")) || p!=customer || shop!=near){
                reply.error(id,"Открой магазин заново");return;
            }
            if(index<0 || index>=Traders.ITEMS.length || (index<3?1:2)!=near){
                reply.error(id,"Товар недоступен");return;
            }
            BigDecimal price=BigDecimal.valueOf(Traders.COST[index]);
            if(rub.compareTo(price)<0){reply.error(id,"Недостаточно рублей");return;}
            String key=Traders.ITEMS[index];
            ConsumableContent content=BrainOut.ContentMgr.get(key,ConsumableContent.class);
            PlayerOwnerComponent owner=p.getComponent(PlayerOwnerComponent.class);
            if(content==null || owner==null || (Traders.NOTE.equals(key) && hint==null)){
                reply.error(id,"Товар недоступен");return;
            }
            ItemComponent item=content.getComponent(ItemComponent.class);
            ConsumableContainer inv=owner.getConsumableContainer();
            inv.updateWeight();
            if(item==null || inv.getWeight()+item.getWeight()>p.getMaxOverweight()+0.0001f){
                reply.error(id,"Недостаточно места в рюкзаке");return;
            }
            ticket=null;
            inv.putConsumable(1,Traders.restore(content,Traders.cycle,hint));
            inv.updateWeight();
            rub=rub.subtract(price);
            profile.economy.put("rub",rub.toPlainString());
            ((com.desertkun.brainout.mode.ServerFreeRealization)com.desertkun.brainout.BrainOutServer.Controller
                .getGameMode().getRealization()).snapshotFriendsInventory(client,inv);
            profile.setDirty();
            profile.flush();
            client.sendConsumable();
        }else if(!"open".equals(op)){
            reply.error(id,"Неизвестная операция");return;
        }
        customer=p;
        shop=near;
        ticket=UUID.randomUUID().toString();
        reply.success(id,new JSONObject().put("ticket",ticket).put("rub",rub.toPlainString()));
    }
}
