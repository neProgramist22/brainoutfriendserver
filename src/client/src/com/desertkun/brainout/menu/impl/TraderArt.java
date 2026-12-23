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
    public static AtlasRegion icon(String name){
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
    static TextureRegion outline(){
        Texture border=textures.computeIfAbsent("mine-border",id->{
            com.badlogic.gdx.graphics.Pixmap pix=new com.badlogic.gdx.graphics.Pixmap(36,24,com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
            pix.setColor(1,1,1,1);
            pix.drawRectangle(0,0,36,24);
            pix.drawRectangle(1,1,34,22);
            Texture result=new Texture(pix);
            pix.dispose();
            return result;
        });
        return new TextureRegion(border);
    }
    public static void dispose(){
        for(Texture t:textures.values())t.dispose();
        textures.clear();
    }
}
