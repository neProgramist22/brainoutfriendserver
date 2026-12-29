package com.desertkun.brainout.bot.freeplay;

import com.desertkun.brainout.data.active.PlayerData;
import com.desertkun.brainout.data.active.PortalData;
import com.desertkun.brainout.data.components.ActiveProgressComponentData;
import com.desertkun.brainout.data.components.ServerPortalComponentData;
import com.desertkun.brainout.bot.Task;
import com.desertkun.brainout.bot.TaskStack;

public class TaskZombie extends Task
{
    public TaskZombie(TaskStack stack)
    {
        super(stack);
    }

    private PlayerData target;
    private final java.util.Deque<PortalData> trail=new java.util.ArrayDeque<>();
    private float trailTime;
    private float attackDelay;

    public void crossed(PlayerData player, PortalData door, PortalData exit){
        if(player!=target)return;
        if(exit.getMap()==null || exit.getMap().isSafeMap() || exit.getMap()==getMap() ||
           trail.size()>=8 || (trail.isEmpty() && door.getMap()!=getMap())){
            trail.clear();
            return;
        }
        trail.addLast(door);
        trailTime=45;
    }

    private boolean pursue(float dt){
        if(trail.isEmpty() || target==null || !target.isAlive() || target.getMap()==null ||
           target.getMap()==getMap() || target.getMap().isSafeMap() || (trailTime-=dt)<=0)return false;
        while(!trail.isEmpty() && trail.peek().getMap()!=getMap())trail.removeFirst();
        if(trail.isEmpty())return false;
        PortalData door=trail.peek();
        ServerPortalComponentData portal=door.getComponent(ServerPortalComponentData.class);
        if(portal==null || door.isLocked())return false;
        PlayerData zombie=getPlayerData();
        if(com.badlogic.gdx.math.Vector2.dst2(door.getX(),door.getY(),zombie.getX(),zombie.getY())>5){
            if(!getController().isFollowing(door))
                getController().follow(door,null,getController()::stopFollowing,null,1.3f);
        }else{
            getController().stopFollowing();
            ActiveProgressComponentData progress=zombie.getComponent(ActiveProgressComponentData.class);
            if(progress==null)return false;
            if(!progress.isRunning())portal.enter(null,zombie);
        }
        return true;
    }

    @Override
    protected void update(float dt)
    {
        attackDelay -= dt;
        if(pursue(dt))return;
        trail.clear();
        com.desertkun.brainout.data.active.PlayerData nearest=null;
        float best=Float.MAX_VALUE;
        for(com.desertkun.brainout.client.Client c : com.desertkun.brainout.BrainOutServer.Controller.getClients().values()) {
            com.desertkun.brainout.data.active.PlayerData p=c.getPlayerData();
            if(!(c instanceof com.desertkun.brainout.client.PlayerClient) || p==null || !p.isAlive() || p.getMap()==null || p.getMap()!=getMap() || p.getMap().isSafeMap()) continue;
            float d=com.badlogic.gdx.math.Vector2.dst2(p.getX(),p.getY(),getPlayerData().getX(),getPlayerData().getY());
            if(d<best){best=d;nearest=p;}
        }
        for(com.desertkun.brainout.data.active.ActiveData a:getMap().getActives().values()){
            if(!(a instanceof PlayerData) || !((PlayerData)a).isAlive())continue;
            com.desertkun.brainout.components.ServerFreePartnerBotComponent team=a.getComponent(com.desertkun.brainout.components.ServerFreePartnerBotComponent.class);
            if(!com.desertkun.brainout.mode.freeplay.TaskPatrol.member(team))continue;
            float d=com.badlogic.gdx.math.Vector2.dst2(a.getX(),a.getY(),getPlayerData().getX(),getPlayerData().getY());
            if(d<best && d<48*48){best=d;nearest=(PlayerData)a;}
        }
        target=nearest;
        if(nearest==null){getController().stopFollowing();return;}
        if(best>6.25f || getMap().rayCast(getPlayerData().getX(),getPlayerData().getY(),nearest.getX(),nearest.getY())) {
            if(!getController().isFollowing(nearest)) getController().follow(nearest,null,getController()::stopFollowing,null,1.3f);
            return;
        }
        getController().stopFollowing();
        if(attackDelay>0)return;
        attackDelay=1f;
        com.desertkun.brainout.data.components.HealthComponentData health=nearest.getComponentWithSubclass(com.desertkun.brainout.data.components.HealthComponentData.class);
        if(health==null || health.isImmortal())return;
        com.desertkun.brainout.data.active.ActiveData attacker=getPlayerData();
        if(attacker!=null)
            com.desertkun.brainout.BrainOutServer.Controller.getClients().sendUDP(
                new com.desertkun.brainout.common.msg.server.LaunchEffectMsg(
                    attacker.getDimension(),attacker.getX(),attacker.getY(),
                    "friends-zombie-attack"));
        health.damage((com.desertkun.brainout.events.DamageEvent)com.desertkun.brainout.events.DamageEvent.obtain(
            15,-1,null,null,nearest.getX(),nearest.getY(),0,"zombie"));
        com.desertkun.brainout.data.components.FreeplayPlayerComponentData fp=nearest.getComponent(com.desertkun.brainout.data.components.FreeplayPlayerComponentData.class);
        if(fp!=null && !com.desertkun.brainout.mode.RankedDuels.arena(nearest)){fp.addRadio(20);fp.sync();}
    }
}
