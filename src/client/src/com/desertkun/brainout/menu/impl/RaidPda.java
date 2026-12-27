package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.client.SocialController;
import org.json.JSONObject;

final class RaidPda extends Group {
    // Pixel coordinates on the 1280 x 900 artwork, ordered like the non-loop segments.
    private static final int[][] Y = {{203,330,395,453,516,580,652,725},
        {172,224,274,330,391,452,524,587,651},{176,234,296,359,418,478,536,591,651},{763,763}};
    private static final int[][] WIDTH = {{100,100,154,110,143,100,132,132},
        {176,154,110,187,143,110,165,187,220},{132,121,110,121,143,121,100,100,100},{126,126}};
    private final Texture map = new Texture(Gdx.files.classpath("raid/pda.png"));
    private final Texture details = new Texture(Gdx.files.classpath("raid/details.png"));
    private final Group overlay = new Group();
    private float delay;
    private int serial;
    private int last = -1;
    private boolean closed;

    RaidPda() {
        setTouchable(Touchable.disabled);
        setSize(1280,900);
        map.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        addActor(new Image(map));
        addActor(overlay);
    }

    private void part(int u,int v,int w,int h,int x,int y,int width,int height) {
        Image image = new Image(new TextureRegion(details,u,v,w,h));
        image.setBounds(x,900-y-height,width,height);
        if (u==0 && v==0) image.setColor(.61f,1f,.42f,1f);
        overlay.addActor(image);
    }

    void display(JSONObject data) {
        String region=data.optString("region");
        int row="default".equals(region)?0:"forest".equals(region)?1:"swamp2".equals(region)?2:
            "passage".equals(region)?3:4;
        int n=data.optInt("sector",-1), exits=data.getInt("exits");
        int state=(row*32+n+1)*4+exits;
        if(last==state)return;
        last=state;
        overlay.clearChildren();
        part((exits&1)!=0?16:120,0,96,32,331,500,96,32);
        part((exits&2)!=0?16:120,0,96,32,1081,575,96,32);
        if(row>=Y.length || n<0 || n>=Y[row].length)return;
        int x=row==0?252:row==1?640:row==2?1025:n==0?470:737;
        int y=Y[row][n], half=WIDTH[row][n]/2+5;
        part(0,40,22,24,x-half-27,y-12,22,24);
        for(int side:new int[]{-1,1}) {
            part(0,0,6,6,x-half,y+side*19-2,2*half,4);
            part(0,0,6,6,x+side*half-2,y-21,4,42);
        }
        if(row<3)part(0,0,6,6,x-97,147,194,3);
    }

    void refresh(float dt,float width,float height) {
        float scale=Math.min(width/1280f,height/900f);
        setScale(scale);
        setPosition((width-1280*scale)/2,(height-900*scale)/2);
        delay-=dt;
        if(delay>0)return;
        delay=4;
        final int request=++serial;
        BrainOutClient.SocialController.sendRequest("friends_pda",new JSONObject(),new SocialController.RequestCallback(){
            public void success(JSONObject reply) {
                Gdx.app.postRunnable(()->{
                    if(closed || serial!=request)return;
                    display(reply);
                    delay=.65f;
                });
            }
            public void error(String reason) {
                Gdx.app.postRunnable(()->{
                    if(closed || serial!=request)return;
                    overlay.clearChildren();
                    last=-1;
                    delay=2;
                });
            }
        });
    }
    void dispose() {
        closed=true;
        remove();
        map.dispose();
        details.dispose();
    }
}
