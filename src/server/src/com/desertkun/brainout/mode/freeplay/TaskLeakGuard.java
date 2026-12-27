package com.desertkun.brainout.mode.freeplay;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.desertkun.brainout.BrainOutServer;
import com.desertkun.brainout.Constants;
import com.desertkun.brainout.bot.Task;
import com.desertkun.brainout.bot.TaskFollowAndShootTarget;
import com.desertkun.brainout.bot.TaskStack;
import com.desertkun.brainout.client.Client;
import com.desertkun.brainout.client.PlayerClient;
import com.desertkun.brainout.data.active.*;
import com.desertkun.brainout.components.ServerFreePartnerBotComponent;
import com.desertkun.brainout.data.components.ServerPortalComponentData;
import com.desertkun.brainout.utils.RandomValue;

public final class TaskLeakGuard extends Task {
    private final ActiveData post;
    private float scan;
    public TaskLeakGuard(TaskStack stack, ActiveData post) {
        super(stack);
        this.post = post;
    }
    @Override protected void update(float dt) {
        scan -= dt;
        if (scan > 0) return;
        scan = .3f;
        PlayerData me = getPlayerData();
        PlayerData target = null;
        float best = 96 * 96;
        for (Client c : BrainOutServer.Controller.getClients().values()) {
            if (!(c instanceof PlayerClient)) continue;
            PlayerData p = c.getPlayerData();
            if (p == null || !p.isAlive() || p.getMap() != getMap()) continue;
            float distance = Vector2.dst2(p.getX(),p.getY(),me.getX(),me.getY());
            if (distance < best && getController().checkVisibility(p,96,null)) {
                target = p;
                best = distance;
            }
        }
        if (target != null) {
            final PlayerData enemy = target;
            getController().stopFollowing();
            pushTask(new TaskFollowAndShootTarget(getStack(),enemy,new RandomValue(.5f,1f),new RandomValue(.45f,1f)) {
                private float lost;
                @Override protected void update(float delta) {
                    if (!enemy.isAlive() || enemy.getMap()!=getMap() ||
                        (lost = getController().checkVisibility(enemy,96,null) ? 0 : lost + delta) > 3) {
                        getController().stopFollowing();
                        openFire(false);
                        setAim(false);
                        pop();
                    } else super.update(delta);
                }
            });
        } else if (Vector2.dst2(post.getX(),post.getY(),me.getX(),me.getY()) > 4 &&
                   !getController().isFollowing(post)) {
            getController().follow(post,getController()::stopFollowing,getController()::stopFollowing,null);
        }
    }
}
