package com.desertkun.brainout.data;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.desertkun.brainout.Constants;

/** Shared 16:9 viewing area, independent of HUD resolution. */
public final class FreeplayView {
    private FreeplayView() {}
    public static boolean active() {
        return Map.GetWatcherMap(Map.class) instanceof FreePlayMap;
    }
    private static float fit(float w, float h) {
        return w>0 && h>0 ? Math.min(w/1920f,h/1080f) : 1f;
    }
    static float factor() {
        return fit(Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
    }
    public static float aimRadius() {
        float height=active()?1080f:Math.min(Gdx.graphics.getWidth(),Gdx.graphics.getHeight());
        return height*.4f/Constants.Graphics.RES_SIZE;
    }
    public static boolean contains(float x,float y,float w,float h){
        float f=fit(w,h);
        return Math.abs(x-w*.5f)<960*f && Math.abs(y-h*.5f)<540*f;
    }
    // Clip the world after lighting and before the interface. Use real framebuffer pixels.
    public static void mask(){
        if(!active())return;
        int w=Gdx.graphics.getBackBufferWidth(),h=Gdx.graphics.getBackBufferHeight();
        float f=fit(w,h);
        int x=Math.round(w*.5f-960*f),y=Math.round(h*.5f-540*f);
        if(x<=0 && y<=0)return;
        GL20 gl=Gdx.gl;
        gl.glEnable(GL20.GL_SCISSOR_TEST);
        try{
            gl.glClearColor(0,0,0,1);
            if(x>0){
                gl.glScissor(0,0,x,h);gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
                gl.glScissor(w-x,0,x,h);gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            }else{
                gl.glScissor(0,0,w,y);gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
                gl.glScissor(0,h-y,w,y);gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            }
        }finally{
            gl.glDisable(GL20.GL_SCISSOR_TEST);
        }
    }
}
