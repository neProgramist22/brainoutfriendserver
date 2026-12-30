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
import com.desertkun.brainout.content.active.Player;
import com.badlogic.gdx.math.MathUtils;

public class TaskPatrol extends Task {
    public final PlayerData actor;
    public final String home;
    private PlayerData enemy;
    private PortalData entrance, back;
    private float scan, heal, search, lastX, lastY, walk;
    private final float left, right;
    private float direction, previousX;
    private boolean returning;

    private void rest(){
        getController().stopFollowing();
        direction=0;
        walk=MathUtils.random(2f,5f);
    }

    private void patrol(){
        float x=actor.getX();
        if(x<left || x>right){
            // After a chase use navigation only until back in the home sector.
            ActiveData nearest=null;
            float best=Float.MAX_VALUE;
            for(ActiveData a:getMap().getActives().values()){
                if(!(a instanceof ItemData || a instanceof PortalData) || a.getX()<left || a.getX()>right)continue;
                float distance=Vector2.dst2(x,actor.getY(),a.getX(),a.getY());
                if(distance<best){nearest=a;best=distance;}
            }
            returning=true;
            if(nearest!=null){approach(nearest);return;}
            getController().stopFollowing();
            getController().setMoveDirection(x<left?.45f:-.45f,0);
            return;
        }
        if(returning || getController().isFollowingAnything()){
            returning=false;rest();return;
        }
        if(direction==0){
            if(walk>0)return;
            direction=x<left+3?1:x>right-3?-1:MathUtils.randomBoolean()?1:-1;
            walk=MathUtils.random(2f,5f);
        }else if(walk<=0 || Math.abs(previousX-x)<.08f ||
                 (direction<0 && x<=left+2) || (direction>0 && x>=right-2)){
            rest();return;
        }
        previousX=x;
        getController().stopFollowing();
        getController().setMoveDirection(direction*.45f,0);
    }

    public TaskPatrol(TaskStack stack,PlayerData actor,int start,int end) {
        super(stack);
        this.actor=actor;
        home=actor.getDimension();
        left=start+1;right=end-1;
        walk=MathUtils.random(2f,5f);
    }

    public static boolean member(ServerFreePartnerBotComponent group) {
        return group!=null && "patrol".equals(group.getPartyId());
    }

    private boolean hostile(PlayerData p){
        if(p==actor || !p.isAlive() || p.getMap()!=getMap())return false;
        ServerFreePartnerBotComponent team=p.getComponent(ServerFreePartnerBotComponent.class);
        if(team==null)return p.getOwnerId()>=0;
        String id=team.getPartyId();
        return "night-zombies".equals(id) || (id!=null && id.endsWith("-guards"));
    }

    private void remember(ActiveData p){
        lastX=p.getX();lastY=p.getY();search=15;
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
        scan-=dt;heal-=dt;search-=dt;walk-=dt;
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
            if(getController().checkVisibility(p,range,null)){
                best=d;target=p;
            }
        }
        if(target!=null){
            if(direction!=0 || returning){returning=false;rest();}
            setState(Player.State.normal);
            enemy=target;remember(enemy);entrance=null;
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
        setState(Player.State.normal);
        if(outside && entrance!=null && search>0 && !entrance.isLocked()){enter(entrance);return;}
        if(!outside && search<=0){enter(back);return;}
        if(!outside && entrance!=null){entrance=null;lastX=back.getX();lastY=back.getY();}
        if(search<=0){
            if(enemy!=null){enemy=null;entrance=null;rest();}
            patrol();return;
        }
        if(direction!=0)rest();
        float goal=lastX;
        ActiveData anchor=null;
        float min=Float.MAX_VALUE;
        for(ActiveData a:getMap().getActives().values()){
            if(!(a instanceof ItemData || a instanceof PortalData))continue;
            float d=Vector2.dst2(a.getX(),a.getY(),goal,lastY);
            if(d<min){min=d;anchor=a;}
        }
        if(anchor!=null)approach(anchor);
    }
}
