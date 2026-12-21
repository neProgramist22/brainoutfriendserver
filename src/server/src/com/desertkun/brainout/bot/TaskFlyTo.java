package com.desertkun.brainout.bot;

import com.badlogic.gdx.math.MathUtils;
import com.desertkun.brainout.BrainOutServer;
import com.desertkun.brainout.common.msg.server.LaunchEffectMsg;
import com.desertkun.brainout.Constants;
import com.desertkun.brainout.data.Map;
import com.desertkun.brainout.data.active.ActiveData;
import com.desertkun.brainout.data.active.ItemData;

public class TaskFlyTo extends Task
{
    private final ActiveData flyTo;
    private final boolean interrupt;
    private float followFor, scan = 1f, dive;
    private ActiveData prey;
    private float warningTime;

    public TaskFlyTo(TaskStack stack, ActiveData flyTo, boolean interrupt)
    {
        super(stack);

        this.flyTo = flyTo;
        followFor = MathUtils.random(5.0f, 10.0f);
        this.interrupt = interrupt;
    }

    @Override
    protected void update(float dt)
    {
        if ("player-crow".equals(getPlayerData().getCreator().getID()) && !getMap().isSafeMap()) {
            getPlayerData().crowDiving = prey!=null;
            scan -= dt;
            if (prey == null && scan <= 0) {
                scan = 4;
                if (MathUtils.randomBoolean(0.20f)) {
                    prey = getMap().getClosestActive(Float.MAX_VALUE,getPlayerData().getX(),getPlayerData().getY(),
                        com.desertkun.brainout.data.active.PlayerData.class,
                        a -> a.isAlive() && com.desertkun.brainout.BrainOutServer.Controller.getClients().get(a.getOwnerId()) instanceof com.desertkun.brainout.client.PlayerClient &&
                        BrainOutServer.Controller.getClients().get(a.getOwnerId()).canSeePoint(getPlayerData().getX(),getPlayerData().getY()) && !getMap().rayCast(getPlayerData().getX(), getPlayerData().getY(), a.getX(), a.getY()));
                    if (prey != null) {
                        getController().stopFollowing();
                        warningTime = 0.75f;
                        dive = 3f + com.badlogic.gdx.math.Vector2.dst(prey.getX(),prey.getY(),getPlayerData().getX(),getPlayerData().getY()) / 12f;
                        ActiveData crow = getPlayerData();
                        BrainOutServer.Controller.getClients().sendTCP(new LaunchEffectMsg(
                            crow.getDimension(), crow.getX(), crow.getY(), "friends-crow-warning"));
                        return;
                    }
                }
            }
            if (prey != null) {
                if (!prey.isAlive() || prey.getMap()!=getMap() ||
                    !prey.getDimension().equals(getPlayerData().getDimension()) ||
                    getMap().getActiveData(prey.getId()) != prey) {
                    prey=null;
                    warningTime=0;
                    scan=4;
                    getController().stopFollowing();
                    pop();
                    return;
                }
                if (warningTime > 0) {
                    warningTime -= dt;
                    if (warningTime > 0) return;
                }
                dive -= dt;
                if (dive <= 0 || !prey.isAlive() || prey.getMap()!=getMap()) {
                    prey=null;getController().stopFollowing();
                } else {
                    if (!getController().isFollowing(prey)) getController().followDirectly(prey,()->{
                        ActiveData hit=prey;
                        prey=null;
                        getController().stopFollowing();
                        if(hit!=null && hit.isAlive() && hit.getMap()==getMap() &&
                           com.badlogic.gdx.math.Vector2.dst2(hit.getX(),hit.getY(),getPlayerData().getX(),getPlayerData().getY())<9 &&
                           !getMap().rayCast(getPlayerData().getX(), getPlayerData().getY(), hit.getX(), hit.getY())) {
                            BrainOutServer.Controller.getClients().sendUDP(new LaunchEffectMsg(
                                hit.getDimension(), hit.getX(), hit.getY(), "friends-crow-hit"));
                            com.desertkun.brainout.BrainOutServer.EventMgr.sendDelayedEvent(hit,
                              com.desertkun.brainout.events.DamageEvent.obtain(5,-1,null,null,hit.getX(),hit.getY(),0,"crow"));
                        }
                    });
                    return;
                }
            }
        }
        if (interrupt)
        {
            followFor -= dt;

            if (followFor < 0)
            {
                followFor = MathUtils.random(5.0f, 10.0f);
                switch (MathUtils.random(0, 1))
                {
                    case 0:
                    {
                        getController().stopFollowing();
                        pushTask(new TaskWait(getStack(), MathUtils.random(2.0f, 5.0f)));
                        break;
                    }
                    case 1:
                    {
                        getController().stopFollowing();
                        pop();
                        break;
                    }
                }
            }
        }

        if (getController().isFollowing(flyTo))
            return;

        getController().followDirectly(flyTo, this::done);
    }

    private void done()
    {
        getController().stopFollowing();
        pop();
    }
}
