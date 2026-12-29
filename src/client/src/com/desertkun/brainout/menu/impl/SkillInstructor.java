package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.data.interfaces.*;
import com.desertkun.brainout.menu.ui.UIAnimation;
import com.desertkun.brainout.utils.Traders;

public final class SkillInstructor implements Renderable {
    private UIAnimation model;
    private float elapsed;
    private long frame = -1;

    // "stay" contains only setup keys. Start from the bind pose on each frame
    // so the breathing motion never accumulates or inherits the local player's gear.
    private void idle(com.esotericsoftware.spine.Skeleton sk) {
        long current = com.badlogic.gdx.Gdx.graphics.getFrameId();
        if (frame != current) {
            frame = current;
            elapsed += Math.min(.1f, com.badlogic.gdx.Gdx.graphics.getDeltaTime());
        }
        sk.setBonesToSetupPose();
        float phase = elapsed * (1.85f + .18f * index) + index * 2.1f;
        float breath = com.badlogic.gdx.math.MathUtils.sin(phase);
        float glance = com.badlogic.gdx.math.MathUtils.sin(phase * .43f);
        com.esotericsoftware.spine.Bone shoulders = sk.findBone("root-hands");
        com.esotericsoftware.spine.Bone head = sk.findBone("head-root");
        com.esotericsoftware.spine.Bone arm = sk.findBone("hand1");
        shoulders.setX(shoulders.getX() * (1f + .085f * breath));
        shoulders.setRotation(shoulders.getRotation() + 3f * breath);
        head.setX(head.getX() * (1f + .105f * breath));
        head.setRotation(head.getRotation() + 5f * glance - 2f * breath);
        arm.setRotation(arm.getRotation() + 5f * glance);
    }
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
            com.desertkun.brainout.content.Animation actor=BrainOutClient.ContentMgr.get(
                "anim-actor",com.desertkun.brainout.content.Animation.class);
            com.desertkun.brainout.content.PlayerSkin trainer=BrainOutClient.ContentMgr.get(
                "skin-player-"+new String[]{"sergeant","doctor","engineer","alpha"}[index],com.desertkun.brainout.content.PlayerSkin.class);
            if(actor==null || trainer==null || trainer.getData()==null)return;
            model=new UIAnimation(actor);
            com.esotericsoftware.spine.Skeleton sk=model.getSkeleton();
            sk.setSkin(trainer.getData());
            sk.setToSetupPose();
            sk.getRootBone().setPosition(0,0);
            sk.updateWorldTransform();
            sk.getBounds(origin,extent,vertices);
            if(!(extent.y>0)){model=null;return;}
            com.badlogic.gdx.graphics.Texture tex=TraderArt.texture(index==3?"duel":index==0?"kiosk":"shops");
            int w=index==0||index==3?tex.getWidth():tex.getWidth()/2,x=index==2?w:0;
            cabin=new TextureRegion(tex,x,0,w,tex.getHeight());
            int top=(int)(tex.getHeight()*(index==0||index==3?.615f:.58f));
            counter=new TextureRegion(tex,x,top,w,tex.getHeight()-top);
        }
        float x=Traders.x(index),y=63.75f,w=6.6f,h=5.95f,scale=7.7f/extent.y;
        float color=batch.getPackedColor();
        // Tone down bright baked highlights at night before the local light pass.
        float light=com.badlogic.gdx.math.MathUtils.clamp(map.getAmbientBrightness(),0,1);
        float shade=.74f+.26f*light;
        float blue=.82f+.18f*light;
        model.getSkeleton().getColor().set(shade,shade,blue,1);
        batch.setColor(shade,shade,blue,1);
        batch.draw(cabin,x-w/2,y,w,h);
        com.esotericsoftware.spine.Skeleton sk=model.getSkeleton();
        idle(sk);
        sk.getRootBone().setPosition(0,0);
        sk.getRootBone().setScale(scale);
        sk.setPosition(x-(origin.x+extent.x/2)*scale-.3f,y-origin.y*scale-2.05f);
        sk.updateWorldTransform();
        BrainOutClient.SkeletonRndr.draw(batch,sk);
        batch.setColor(shade,shade,blue,1);
        batch.draw(counter,x-w/2,y,w,h*counter.getRegionHeight()/cabin.getRegionHeight());
        batch.setPackedColor(color);
    }
}
