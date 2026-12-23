package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.data.active.PlayerData;
import com.desertkun.brainout.data.components.PlayerAnimationComponentData;
import com.desertkun.brainout.data.interfaces.*;
import com.desertkun.brainout.menu.ui.UIAnimation;
import com.desertkun.brainout.utils.Traders;
import com.desertkun.brainout.client.states.CSGame;

public final class SkillInstructor implements Renderable {
    private UIAnimation model;
    private final Vector2 origin=new Vector2(),extent=new Vector2();
    private final FloatArray vertices=new FloatArray();
    private final int index;
    private TextureRegion cabin,counter;
    private final com.desertkun.brainout.data.ClientMap map;
    public SkillInstructor(int index, com.desertkun.brainout.data.ClientMap map){
        this.index=index;
        this.map=map;
    }
    public boolean hasRender(){return true;}
    public int getLayer(){return 0;}
    public int getZIndex(){return 0;}
    public void render(Batch batch, RenderContext context){
        if(model==null){
            CSGame game=BrainOutClient.ClientController.getState(CSGame.class);
            PlayerData p=game==null?null:game.getPlayerData();
            if(p==null || !"intro".equals(p.getDimension()))return;
            PlayerAnimationComponentData anim=p.getComponent(PlayerAnimationComponentData.class);
            if(anim==null||anim.getSkeleton()==null)return;
            model=new UIAnimation(anim.getContentComponent().getAnimation());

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
                "skin-player-"+new String[]{"sergeant","doctor","engineer"}[index],com.desertkun.brainout.content.PlayerSkin.class);
            if(trainer!=null && trainer.getData()!=null)sk.setSkin(trainer.getData());
            sk.setPosition(0,0);
            sk.getRootBone().setScale(1,1);
            sk.getRootBone().setPosition(0,0);
            com.esotericsoftware.spine.Animation pose=sk.getData().findAnimation("stay");
            if(pose!=null){model.getState().setAnimation(0,pose,true);model.getState().apply(sk);}
            sk.updateWorldTransform();
            sk.getBounds(origin,extent,vertices);
            if(!(extent.y>0)){model=null;return;}
            com.badlogic.gdx.graphics.Texture tex=TraderArt.texture(index==0?"kiosk":"shops");
            int w=index==0?tex.getWidth():tex.getWidth()/2,x=index==2?w:0;
            cabin=new TextureRegion(tex,x,0,w,tex.getHeight());
            int top=(int)(tex.getHeight()*(index==0?.615f:.58f));
            counter=new TextureRegion(tex,x,top,w,tex.getHeight()-top);
        }
        float x=Traders.x(index),y=63.75f,w=6.6f,h=5.95f,scale=4.75f/extent.y;
        float color=batch.getPackedColor();
        // Tone down bright baked highlights at night before the local light pass.
        float light=com.badlogic.gdx.math.MathUtils.clamp(map.getAmbientBrightness(),0,1);
        float shade=.74f+.26f*light;
        float blue=.82f+.18f*light;
        model.getSkeleton().getColor().set(shade,shade,blue,1);
        batch.setColor(shade,shade,blue,1);
        batch.draw(cabin,x-w/2,y,w,h);
        com.esotericsoftware.spine.Skeleton sk=model.getSkeleton();
        model.getState().update(com.badlogic.gdx.Gdx.graphics.getDeltaTime());
        model.getState().apply(sk);
        sk.getRootBone().setScale(scale);
        sk.setPosition(x-(origin.x+extent.x/2)*scale-.3f,y-origin.y*scale+.94f);
        sk.updateWorldTransform();
        BrainOutClient.SkeletonRndr.draw(batch,sk);
        batch.setColor(shade,shade,blue,1);
        batch.draw(counter,x-w/2,y,w,h*counter.getRegionHeight()/cabin.getRegionHeight());
        batch.setPackedColor(color);
    }
}
