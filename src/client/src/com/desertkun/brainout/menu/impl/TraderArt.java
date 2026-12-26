package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.AtlasRegion;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import java.util.HashMap;

public final class TraderArt {
    private static final HashMap<String,Texture> textures=new HashMap<>();
    static Texture texture(String name){
        return textures.computeIfAbsent(name,id->{
            Texture tex=new Texture(Gdx.files.classpath("traders/"+id+".png"),true);
            tex.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);
            return tex;
        });
    }
    static AtlasRegion tea(){
        Texture tex=textures.computeIfAbsent("tea",key->
            new Texture(Gdx.files.classpath("traders/tea.png")));
        return new AtlasRegion(tex,0,0,48,48);
    }
    public static AtlasRegion icon(String name){
        if("trader-tea".equals(name))return tea();
        int i="trader-strength".equals(name)?0:"trader-relief".equals(name)?1:"trader-focus".equals(name)?2:3;
        // Inventory cards draw at native atlas size. Keep the high resolution
        // sheets for the shop and HUD, with a separate 48 px inventory atlas.
        String file=i==3?"effects":"goods";
        Texture small=textures.computeIfAbsent("inventory-"+file,key->{
            Pixmap source=new Pixmap(Gdx.files.classpath("traders/"+file+".png"));
            while(source.getWidth()>96){
                int size=Math.max(96,source.getWidth()/2);
                Pixmap next=new Pixmap(size,size,Pixmap.Format.RGBA8888);
                next.setBlending(Pixmap.Blending.None);
                next.setFilter(Pixmap.Filter.BiLinear);
                next.drawPixmap(source,0,0,source.getWidth(),source.getHeight(),0,0,size,size);
                source.dispose();
                source=next;
            }
            Texture result=new Texture(source);
            source.dispose();
            return result;
        });
        return new AtlasRegion(small,i%2*48,i/2*48,48,48);
    }
    static AtlasRegion tile(String file,int i){
        Texture tex=texture(file);
        int size=tex.getWidth()/2;
        return new AtlasRegion(tex,i%2*size,i/2*size,size,size);
    }
    // Build the external ring once, using only the alpha of the loaded mine.
    static TextureRegion outline(){
        Texture border=textures.computeIfAbsent("mine-border",id->{
            AtlasRegion src=com.desertkun.brainout.BrainOutClient.getRegion("claymore");
            com.badlogic.gdx.graphics.TextureData data=src.getTexture().getTextureData();
            if(!data.isPrepared())data.prepare();
            Pixmap atlas=data.consumePixmap();
            int w=src.getRegionWidth(),h=src.getRegionHeight(),pad=5;
            Pixmap mask=new Pixmap(w+2*pad,h+2*pad,Pixmap.Format.RGBA8888);
            try {
                mask.setBlending(Pixmap.Blending.None);
                for(int y=-pad;y<h+pad;y++)for(int x=-pad;x<w+pad;x++){
                    int nearest=pad*pad;
                    for(int sy=Math.max(0,y-pad);sy<=Math.min(h-1,y+pad);sy++)
                        for(int sx=Math.max(0,x-pad);sx<=Math.min(w-1,x+pad);sx++){
                            if((atlas.getPixel(src.getRegionX()+sx,src.getRegionY()+sy)&255)<90)continue;
                            int dx=x-sx,dy=y-sy;
                            nearest=Math.min(nearest,dx*dx+dy*dy);
                        }
                    if(nearest==0 || nearest>=pad*pad)continue;
                    int alpha=nearest<=4?255:nearest<=5?184:nearest<=10?80:nearest<=16?36:14;
                    mask.drawPixel(x+pad,y+pad,0xffffff00|alpha);
                }
                return new Texture(mask);
            }finally{
                mask.dispose();
                if(data.disposePixmap())atlas.dispose();
            }
        });
        return new TextureRegion(border);
    }
    public static void dispose(){
        for(Texture t:textures.values())t.dispose();
        textures.clear();
    }
}
