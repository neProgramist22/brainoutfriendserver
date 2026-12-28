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

public class TaskBankGuard extends Task {
    private boolean entry;
    private float scan;
    private ActiveData post;
    private ActiveData crossing;
    private String crossingDimension;

    public TaskBankGuard(TaskStack stack) { super(stack); }
    public void enterBank() { entry=true; }

    private float distance(ActiveData a, ActiveData b) {
        return Vector2.dst2(a.getX(),a.getY(),b.getX(),b.getY());
    }

    private void cross(String tag) {
        ActiveData door=getMap().getActiveForTag_(Constants.ActiveTags.PORTAL,
            a -> a instanceof PortalData && tag.equals(((PortalData)a).getTag()));
        if(door==null)return;
        if(distance(getPlayerData(),door)<5f) {
            door.getComponent(ServerPortalComponentData.class).enter(null,getPlayerData());
        } else if(!getController().isFollowing(door)) {
            getController().follow(door,null,getController()::stopFollowing,null,1.3f);
        }
    }

    public static boolean insideBunker(String dim)
    {
        // Connected interior beyond the entrance chamber. Rooms 7 and 8 only open outside.
        return "fr-part-bunker-1".equals(dim) || "fr-part-bunker-3".equals(dim) ||
            "fr-part-bunker-4".equals(dim);
    }

    private ActiveData randomBunkerDoor() {
        Array<ActiveData> doors = new Array<>();
        for (ActiveData a : getMap().getActives().values()) {
            if (!(a instanceof PortalData) || distance(a, getPlayerData()) < 9) continue;
            ServerPortalComponentData sp = a.getComponent(ServerPortalComponentData.class);
            PortalData other = sp == null ? null : sp.getOtherPortal();
            if (other != null && insideBunker(other.getDimension())) doors.add(a);
        }
        return doors.size > 0 ? doors.random() : null;
    }

    private void goThrough(ActiveData door) {
        if (distance(getPlayerData(), door) < 5f) {
            door.getComponent(ServerPortalComponentData.class).enter(null, getPlayerData());
        } else if (!getController().isFollowing(door)) {
            getController().follow(door, null, () -> {
                getController().stopFollowing();
                crossing = null;
            }, null, 1.3f);
        }
    }

    private String nextDoor(String current, String target) {
        if(current.endsWith("-1"))return "door-bank-2";
        if(current.endsWith("-3"))return "door-bank-3";
        if(current.endsWith("-4"))return "door-bank-4";
        return "door-bank-"+target.charAt(target.length()-1);
    }

    @Override protected void update(float dt) {
        scan-=dt;
        if(scan>0)return;
        scan=insideBunker(getMap().getDimension()) ? .3f : .5f;
        String dim=getPlayerData().getDimension();
        boolean outside=getMap() instanceof com.desertkun.brainout.data.ServerFreeplayMap &&
            ((com.desertkun.brainout.data.ServerFreeplayMap)getMap()).getRaidRegion()!=null, bunker=insideBunker(dim);

        ServerFreePartnerBotComponent party =
            getPlayerData().getComponent(ServerFreePartnerBotComponent.class);
        boolean bunkerGuard = party != null && "bunker-guards".equals(party.getPartyId());

        // страховка: если охрана бункера всё-таки оказалась снаружи — вернуть её к ближайшему входу
        if (bunkerGuard && !bunker) {
            ActiveData door = getMap() == null ? null : getMap().getActiveForTag_(Constants.ActiveTags.PORTAL,
                a -> a instanceof PortalData && ((PortalData) a).getTag() != null &&
                    ((PortalData) a).getTag().startsWith("fr-door-bunker"));

            if (door != null) {
                if (distance(getPlayerData(), door) < 5f) {
                    door.getComponent(ServerPortalComponentData.class).enter(null, getPlayerData());
                } else if (!getController().isFollowing(door)) {
                    getController().follow(door, null, getController()::stopFollowing, null, 1.3f);
                }
            }

            return;
        }

        if(crossing!=null){
            if(dim.equals(crossingDimension)){goThrough(crossing);return;}
            crossing=null;
        }
        if(outside && entry){cross("door-bank-1");return;}
        if(outside && post==null)post=getMap().getActiveForTag_(Constants.ActiveTags.PORTAL,
            a->a instanceof PortalData && "door-bank-1".equals(((PortalData)a).getTag()));
        PlayerData target=null;
        float best=Float.MAX_VALUE;
        for(Client c:BrainOutServer.Controller.getClients().values()){
            PlayerData p=c.getPlayerData();
            if(!(c instanceof PlayerClient)||p==null||!p.isAlive())continue;
            boolean local=p.getMap()==getMap();
            if(!local && (outside || !p.getDimension().startsWith(bunker?"fr-part-bunker":"fr-part-bank")))continue;
            if(outside && (post==null || distance(post,p)>40*40))continue;
            if(bunker && !(local && getController().checkVisibility(p,96,null)))continue;
            float d=local?distance(p,getPlayerData()):Float.MAX_VALUE/2;
            if(d<best){best=d;target=p;}
        }
        if(target==null){
            if(outside){
                if(post!=null && distance(post,getPlayerData())>9*9 && !getController().isFollowing(post))
                    getController().follow(post,null,getController()::stopFollowing,null);
            } else if(!getController().isFollowingAnything()){
                if(bunker && MathUtils.randomBoolean(0.3f)){
                    ActiveData door=randomBunkerDoor();
                    if(door!=null){
                        crossing=door;
                        crossingDimension=dim;
                        goThrough(door);
                        return;
                    }
                }
                Array<ActiveData> points=new Array<>();
                for(ActiveData a:getMap().getActives().values())
                    if((a instanceof PortalData || a instanceof ItemData) && distance(a,getPlayerData())>9)points.add(a);
                if(points.size>0)getController().follow(points.random(),getController()::stopFollowing,getController()::stopFollowing,null);
            }
            return;
        }
        if(!bunker && !outside && target.getMap()!=getMap()){
            cross(nextDoor(dim,target.getDimension()));
            return;
        }
        if(target.getMap()==getMap() && getController().checkVisibility(target,bunker ? 96 : 55,null)){
            if (bunker) getController().stopFollowing();
            final PlayerData enemy=target;
            pushTask(new TaskFollowAndShootTarget(getStack(),enemy,new RandomValue(.5f,1f),bunker ? new RandomValue(.45f,1f) : new RandomValue(.4f,.9f)){
                private float lost;
                @Override protected void update(float delta){
                    if(enemy.getMap()!=getMap() || bunker && (!enemy.isAlive() ||
                        (lost = getController().checkVisibility(enemy,96,null) ? 0 : lost + delta) > 3) || outside && distance(post,enemy)>40*40){
                        getController().stopFollowing();openFire(false);setAim(false);pop();
                    } else super.update(delta);
                }
            });
        } else if(!getController().isFollowing(target)){
            getController().follow(target,null,getController()::stopFollowing,null);
        }
    }
}
