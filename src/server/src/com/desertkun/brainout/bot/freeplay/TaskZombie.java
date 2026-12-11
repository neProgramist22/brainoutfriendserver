package com.desertkun.brainout.bot.freeplay;

import com.desertkun.brainout.bot.Task;
import com.desertkun.brainout.bot.TaskStack;

public class TaskZombie extends Task
{
    public TaskZombie(TaskStack stack)
    {
        super(stack);
    }

    private float attackDelay;
    @Override
    protected void update(float dt)
    {
        attackDelay -= dt;
        com.desertkun.brainout.data.active.PlayerData nearest=null;
        float best=Float.MAX_VALUE;
        for(com.desertkun.brainout.client.Client c : com.desertkun.brainout.BrainOutServer.Controller.getClients().values()) {
            com.desertkun.brainout.data.active.PlayerData p=c.getPlayerData();
            if(!(c instanceof com.desertkun.brainout.client.PlayerClient) || p==null || !p.isAlive() || p.getMap()==null || p.getMap().isSafeMap()) continue;
            float d=com.badlogic.gdx.math.Vector2.dst2(p.getX(),p.getY(),getPlayerData().getX(),getPlayerData().getY());
            if(p.getMap()!=getMap())d+=10000000;
            if(d<best){best=d;nearest=p;}
        }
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
        if(fp!=null){fp.addRadio(20);fp.sync();}
    }
}
