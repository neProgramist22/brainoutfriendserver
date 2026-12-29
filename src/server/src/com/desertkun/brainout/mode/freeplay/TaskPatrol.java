package com.desertkun.brainout.mode.freeplay;

import com.badlogic.gdx.math.Vector2;
import com.desertkun.brainout.BrainOutServer;
import com.desertkun.brainout.bot.Task;
import com.desertkun.brainout.bot.TaskFollowAndShootTarget;
import com.desertkun.brainout.bot.TaskStack;
import com.desertkun.brainout.data.active.*;
import com.desertkun.brainout.components.ServerFreePartnerBotComponent;
import com.desertkun.brainout.data.components.ServerPortalComponentData;
import com.desertkun.brainout.utils.RandomValue;

import com.desertkun.brainout.data.components.HealthComponentData;
import com.desertkun.brainout.data.consumable.ConsumableRecord;
import com.desertkun.brainout.content.active.Player;
import com.badlogic.gdx.math.MathUtils;

public class TaskPatrol extends Task {
    public final PlayerData actor;
    public final String home;
    private final ConsumableRecord weapon;
    private PlayerData enemy;
    private PortalData entrance, back;
    private float scan, heal, camp, search, lastX, lastY, walk;
    private final float start;

    public TaskPatrol(TaskStack stack,PlayerData actor,ConsumableRecord gun,boolean camping) {
        super(stack);
        this.actor=actor;
        home=actor.getDimension();
        start=actor.getX();
        weapon=gun;
        camp=camping?55:0;
    }

    public static boolean member(ServerFreePartnerBotComponent group) {
        return group!=null && ("patrol".equals(group.getPartyId()) || "patrol-camp".equals(group.getPartyId()));
    }

    private boolean hostile(PlayerData p){
        if(p==actor || !p.isAlive() || p.getMap()!=getMap())return false;
        ServerFreePartnerBotComponent team=p.getComponent(ServerFreePartnerBotComponent.class);
        if(team==null)return p.getOwnerId()>=0;
        String id=team.getPartyId();
        return "night-zombies".equals(id) || (id!=null && id.endsWith("-guards"));
    }

    private void remember(ActiveData p){
        lastX=p.getX();lastY=p.getY();search=15;camp=0;
    }
    @Override public void gotShotFrom(ActiveData shooter){
        if(shooter instanceof PlayerData && hostile((PlayerData)shooter))remember(shooter);
    }
    public void crossed(PlayerData p,PortalData door,PortalData exit){
        if(p!=enemy || door.getMap()!=actor.getMap() || !home.equals(actor.getDimension()) ||
            door.isLocked() || exit.isLocked() || exit.getMap()==null || exit.getMap().isSafeMap() ||
            !exit.getDimension().startsWith("fr-part-"))return;
        entrance=door;back=exit;search=15;
    }
    private void approach(ActiveData a){
        if(!getController().isFollowing(a))getController().follow(a,null,getController()::stopFollowing,null,1.3f);
    }
    private void enter(PortalData door){
        if(door==null || door.isLocked() || door.getMap()!=getMap())return;
        if(Vector2.dst2(actor.getX(),actor.getY(),door.getX(),door.getY())>5){approach(door);return;}
        getController().stopFollowing();
        ServerPortalComponentData portal=door.getComponent(ServerPortalComponentData.class);
        if(portal!=null)portal.enter(null,actor);
    }
    @Override protected void update(float dt){
        scan-=dt;camp-=dt;heal-=dt;search-=dt;walk-=dt;
        if(scan>0)return;
        scan=.4f;
        boolean outside=home.equals(actor.getDimension());
        float time=((com.desertkun.brainout.mode.GameModeFree)BrainOutServer.Controller.getGameMode()).getTimeOfDay();
        final float range=time>=.8f?24:48;
        PlayerData target=null;
        float best=range*range;
        for(ActiveData obj:getMap().getActives().values()){
            if(!(obj instanceof PlayerData))continue;
            PlayerData p=(PlayerData)obj;
            float d=Vector2.dst2(actor.getX(),actor.getY(),p.getX(),p.getY());
            if(d>=best || !hostile(p))continue;
            // A guitar has no muzzle. Check the line of sight from the musician instead.
            boolean guitar=actor.getCurrentInstrument()!=null &&
                "instrument-guitar".equals(actor.getCurrentInstrument().getContent().getID());
            if(guitar ? !getMap().rayCast(actor.getX(),actor.getY(),p.getX(),p.getY()) :
                getController().checkVisibility(p,range,null)){
                best=d;target=p;
            }
        }
        if(target!=null){
            setState(Player.State.normal);
            enemy=target;remember(enemy);entrance=null;
            if(actor.getCurrentInstrument()!=((com.desertkun.brainout.content.consumable.impl.InstrumentConsumableItem)weapon.getItem()).getInstrumentData()){
                selectInstrument(weapon);scan=.9f;return;
            }
            final PlayerData focus=enemy;
            pushTask(new TaskFollowAndShootTarget(getStack(),focus,new RandomValue(.4f,.9f),new RandomValue(.45f,1f)){
                private float elapsed;
                @Override protected void update(float delta){
                    elapsed+=delta;
                    if(elapsed>2 || !hostile(focus) || !getController().checkVisibility(focus,range,null)){
                        getController().stopFollowing();openFire(false);setAim(false);pop();
                    } else {remember(focus);super.update(delta);}
                }
            });
            return;
        }
        HealthComponentData h=actor.getComponentWithSubclass(HealthComponentData.class);
        if(heal<=0 && h!=null && h.getHealth()>0 && h.getHealth()<100){
            heal=30;
            if(MathUtils.randomBoolean(.5f)){h.addHealth(30);h.updated(actor);}
        }
        if(camp>0){setState(Player.State.sit);return;}
        setState(Player.State.normal);
        if(outside && entrance!=null && search>0 && !entrance.isLocked()){enter(entrance);return;}
        if(!outside && search<=0){enter(back);return;}
        if(!outside && entrance!=null){entrance=null;lastX=back.getX();lastY=back.getY();}
        if(search<=0)enemy=null;
        if(walk>0 && search<=0 && getController().isFollowingAnything())return;
        float goal=search>0?lastX:Math.max(start-180,Math.min(start+180,actor.getX()+(MathUtils.randomBoolean()?70:-70)));
        ActiveData anchor=null;
        float min=Float.MAX_VALUE;
        for(ActiveData a:getMap().getActives().values()){
            if(!(a instanceof ItemData || a instanceof PortalData))continue;
            float d=Vector2.dst2(a.getX(),a.getY(),goal,search>0?lastY:actor.getY());
            if(d<min){min=d;anchor=a;}
        }
        if(anchor!=null){approach(anchor);walk=10;}
    }
}
