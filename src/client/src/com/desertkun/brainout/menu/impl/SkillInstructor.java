package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.math.*;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.FloatArray;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.data.ClientMap;
import com.desertkun.brainout.data.active.*;
import com.desertkun.brainout.data.components.PlayerAnimationComponentData;
import com.desertkun.brainout.menu.ui.UIAnimation;
import com.desertkun.brainout.utils.FriendSkills;

final class SkillInstructor {
    private UIAnimation model;
    private Label name;
    private final Vector3 point=new Vector3();
    private final Vector2 origin=new Vector2(),extent=new Vector2();
    private final FloatArray vertices=new FloatArray();
    private ActiveData stash;
    void update(ActionPhaseMenu menu,PlayerData p){
        if(p==null||p.getMap()==null||!"intro-4".equals(p.getDimension()))stash=null;
        else if(stash==null||stash.getMap()!=p.getMap())stash=FriendSkills.stash(p);
        if(stash==null){
            if(model!=null){model.remove();name.remove();model=null;}
            return;
        }
        if(model==null){
            PlayerAnimationComponentData anim=p.getComponent(PlayerAnimationComponentData.class);
            if(anim==null||anim.getSkeleton()==null)return;
            model=new UIAnimation(anim.getContentComponent().getAnimation()){
                @Override public void act(float delta){}
            };
            model.setTouchable(Touchable.disabled);
            com.esotericsoftware.spine.Skeleton sk=model.getSkeleton();
            if(anim.getSkeleton().getSkin()!=null)sk.setSkin(anim.getSkeleton().getSkin());
            // Capture an idle pose once. Never attach equipment or weapon skeletons.
            com.esotericsoftware.spine.Skeleton live=anim.getSkeleton();
            for(int i=0;i<live.getBones().size;i++){
                com.esotericsoftware.spine.Bone from=live.getBones().get(i),to=sk.getBones().get(i);
                to.setPosition(from.getX(),from.getY());to.setRotation(from.getRotation());
                to.setScale(from.getScaleX(),from.getScaleY());
            }
            for(int i=0;i<sk.getSlots().size;i++){
                com.esotericsoftware.spine.attachments.Attachment part=live.getSlots().get(i).getAttachment();
                sk.getSlots().get(i).setAttachment(part instanceof com.esotericsoftware.spine.attachments.SkeletonAttachment?null:part);
            }
            com.desertkun.brainout.content.PlayerSkin trainer=BrainOutClient.ContentMgr.get(
                "skin-player-bandit",com.desertkun.brainout.content.PlayerSkin.class);
            if(trainer!=null && trainer.getData()!=null)sk.setSkin(trainer.getData());
            sk.setPosition(0,0);
            sk.getRootBone().setScale(1,1);
            sk.getRootBone().setPosition(0,0);
            com.esotericsoftware.spine.Animation pose=sk.getData().findAnimation("stay");
            if(pose!=null){model.getState().setAnimation(0,pose,true);model.getState().apply(sk);}
            sk.updateWorldTransform();
            sk.getBounds(origin,extent,vertices);
            if(!(extent.y>0)){model=null;return;}
            name=new Label("Инструктор",BrainOutClient.Skin,"title-yellow");
            name.setColor(1,.8f,.35f,1);name.pack();name.setTouchable(Touchable.disabled);
            menu.addActor(model);menu.addActor(name);
        }
        com.badlogic.gdx.graphics.OrthographicCamera camera=((ClientMap)p.getMap()).worldCamera();
        float px=menu.getHeight()/(camera.viewportHeight*camera.zoom);
        camera.project(point.set(stash.getX()-5,stash.getY()-0.85f,0),0,0,menu.getWidth(),menu.getHeight());
        float h=3.55f*px,scale=h/extent.y;
        model.setBounds(point.x-h,point.y-4,2*h,h+10);
        com.esotericsoftware.spine.Skeleton sk=model.getSkeleton();
        sk.getRootBone().setScale(scale);
        if(model.getStage()==null)menu.addActor(model);
        if(name.getStage()==null)menu.addActor(name);
        sk.setPosition(point.x-(origin.x+extent.x/2)*scale,point.y-origin.y*scale);
        sk.updateWorldTransform();
        name.setPosition(point.x-name.getWidth()/2,point.y+h+4);
        name.setVisible(true);
        name.toFront();
    }
}
