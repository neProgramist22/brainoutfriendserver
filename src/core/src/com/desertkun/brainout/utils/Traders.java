package com.desertkun.brainout.utils;

import com.desertkun.brainout.BrainOut;
import com.desertkun.brainout.data.active.PlayerData;
import com.desertkun.brainout.data.components.PlayerBoostersComponentData;
import com.desertkun.brainout.content.consumable.ConsumableContent;
import com.desertkun.brainout.content.consumable.ConsumableItem;
import com.desertkun.brainout.content.consumable.impl.DefaultConsumableItem;

public final class Traders {
    private Traders() {}
    public static final String[] NAMES={"Инструктор","Аптекарь","Хламовщик","Рейтинг дуэли"};
    public static final String[] EFFECTS={"strength","relief","focus","tea"};
    public static final String NOTE="friends-note";
    public static final String[] ITEMS={"friends-strength","friends-relief","friends-focus",
        "freeplay-keys-apartment","freeplay-keys-garage","freeplay-keys-pharm","freeplay-keys-bank",NOTE,
        "consumable-item-bandages","consumable-item-splint","friends-tea","friends-cache"};
    public static final int[] COST={2000,2000,4000,1000,1000,1000,2000,5000,1500,1000,2000,2000};
    public static boolean sells(int shop,int index){
        if(index<0 || index>=ITEMS.length)return false;
        return shop==(index<3 || (index>=8 && index<=10) ? 1 : 2);
    }
    public static volatile int cycle;
    public static float x(int shop){return shop==3?305f:192f-7.5f*shop;}
    public static int near(PlayerData p){
        if(p==null || BrainOut.OnlineEnabled() || !"intro".equals(p.getDimension()) ||
            p.getMap()==null || !p.getMap().isSafeMap() || !p.isAlive() || p.isWounded() ||
            !(Math.abs(p.getY()-65.5f)<2.5f))return -1;
        int shop=-1;
        float distance=5.5f;
        for(int i=0;i<NAMES.length;i++){
            float dx=Math.abs(p.getX()-x(i));
            if(dx<distance){shop=i;distance=dx;}
        }
        return shop;
    }
    public static boolean effect(String key){
        for(String id:EFFECTS)if(id.equals(key))return true;
        return false;
    }
    public static boolean active(PlayerData p,String id){
        PlayerBoostersComponentData effects=p.getComponent(PlayerBoostersComponentData.class);
        return effects!=null && effects.getBooster(id)!=null;
    }
    public static ConsumableItem restore(ConsumableContent c,int epoch,String hint){
        if(!NOTE.equals(c.getID()))return c.acquireConsumableItem();
        DefaultConsumableItem note=new DefaultConsumableItem(c);
        note.noteCycle=epoch;
        note.noteHint=hint;
        return note;
    }
    public static boolean valid(ConsumableItem item){
        if(!(item instanceof DefaultConsumableItem))return false;
        DefaultConsumableItem note=(DefaultConsumableItem)item;
        return cycle>0 && note.noteCycle==cycle && note.noteHint!=null && note.noteHint.length()==4;
    }
    public static String description(ConsumableItem item){
        if(!NOTE.equals(item.getContent().getID()))return item.getContent().getDescription().get();
        return valid(item)?"Код бункера  "+((DefaultConsumableItem)item).noteHint+"   До смены кода":"Устаревший код";
    }
}
