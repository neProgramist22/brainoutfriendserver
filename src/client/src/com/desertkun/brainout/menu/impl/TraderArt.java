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
    private static AtlasRegion cacheKey(boolean small){
        Texture tex=textures.computeIfAbsent(small?"cache-small":"cache",key->{
            Pixmap p=new Pixmap(44,21,Pixmap.Format.RGBA8888);
            p.setColor(0x17181aff);
            p.fillCircle(10,10,9); p.fillRectangle(15,7,28,7);
            p.fillRectangle(31,11,5,6); p.fillRectangle(38,11,5,7);
            p.setColor(0x936643ff);
            p.fillCircle(10,10,8); p.fillRectangle(15,8,27,5);
            p.fillRectangle(32,12,3,4); p.fillRectangle(39,12,3,5);
            p.setColor(0xe6b973ff);
            p.fillCircle(10,9,7); p.fillRectangle(15,8,27,3);
            p.setColor(0xffdf9bff); p.drawLine(18,8,41,8); p.drawLine(7,3,13,3);
            p.setColor(0x65472fff); p.drawLine(19,11,39,11); p.fillCircle(8,10,4);
            p.setBlending(Pixmap.Blending.None); p.setColor(0); p.fillCircle(8,10,3);
            if(small){
                Pixmap q=new Pixmap(24,11,Pixmap.Format.RGBA8888);
                q.drawPixmap(p,0,0,44,21,0,0,24,11); p.dispose(); p=q;
            }
            Texture result=new Texture(p); p.dispose(); return result;
        });
        return new AtlasRegion(tex,0,0,tex.getWidth(),tex.getHeight());
    }
    public static AtlasRegion icon(String name){
        if(name.startsWith("trader-cache")) return cacheKey(name.endsWith("-small"));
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
