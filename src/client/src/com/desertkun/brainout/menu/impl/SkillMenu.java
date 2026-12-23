package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.client.SocialController;
import com.desertkun.brainout.menu.Menu;
import com.desertkun.brainout.online.UserProfile;
import org.json.JSONObject;
import static com.desertkun.brainout.utils.FriendSkills.*;

public class SkillMenu extends Menu {
    private final boolean goals;
    private boolean busy,confirm,closed;
    private int selected,revision;
    private String balance="",message="";
    private Table main;
    private final Texture[] icons=new Texture[15];
    public SkillMenu(boolean goals){this.goals=goals;}
    protected TextureRegion getBackground(){return BrainOutClient.getRegion("bg-ingame");}
    protected MenuAlign getMenuAlign(){return MenuAlign.fill;}
    public boolean lockInput(){return true;}
    public boolean escape(){pop();return true;}
    public void onRelease(){
        closed=true;
        for(Texture icon:icons)if(icon!=null)icon.dispose();
        super.onRelease();
    }
    private Label text(String t){return new Label(t,BrainOutClient.Skin,"title-small");}
    private TextButton button(String t,Runnable action){
        TextButton btn=new TextButton(t,BrainOutClient.Skin,"button-default");
        btn.addListener(new ChangeListener(){public void changed(ChangeEvent e,Actor a){
            if(!busy&&!btn.isDisabled())action.run();
        }});
        return btn;
    }
    private Image art(int i){
        if(icons[i]==null){
            icons[i]=new Texture(Gdx.files.classpath("skill-icons/"+i+".png"));
            icons[i].setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
        }
        return new Image(icons[i]);
    }
    public Table createUI(){
        main=new Table();request("read");return main;
    }
    private void request(String op){
        if(busy)return;
        busy=true;
        BrainOutClient.SocialController.sendRequest("friends_skills",new JSONObject().put("op",op)
            .put("skill",selected).put("revision",revision),new SocialController.RequestCallback(){
            public void success(JSONObject r){Gdx.app.postRunnable(()->{
                if(closed)return;
                UserProfile p=BrainOutClient.ClientController.getUserProfile();
                for(int i=0;i<KEYS.length;i++)p.setInt(key(i),r.optInt(key(i)));
                for(int i=0;i<GOALS.length;i++)p.setInt(goal(i),r.optInt(goal(i)));
                p.setInt("friends-rescue-count",r.optInt("friends-rescue-count"));
                p.setInt("skillpts",available(p));
                revision=r.optInt("revision");balance=r.optString("rub");
                busy=confirm=false;message="";refresh();
            });}
            public void error(String reason){Gdx.app.postRunnable(()->{
                if(closed)return;
                busy=confirm=false;message=reason;refresh();
            });}
        });
    }
    private Table tip;
    private void hideTip(){if(tip!=null){tip.remove();tip=null;}}
    private void bindTip(TextButton button,int index){
        button.addListener(new com.badlogic.gdx.scenes.scene2d.InputListener(){
            com.badlogic.gdx.scenes.scene2d.Action pending;
            public void enter(com.badlogic.gdx.scenes.scene2d.InputEvent event,float x,float y,int pointer,Actor from){
                if(pointer!=-1 || (from!=null && from.isDescendantOf(button)))return;
                pending=com.badlogic.gdx.scenes.scene2d.actions.Actions.delay(.25f,
                    com.badlogic.gdx.scenes.scene2d.actions.Actions.run(()->showTip(button,index)));
                button.addAction(pending);
            }
            public void exit(com.badlogic.gdx.scenes.scene2d.InputEvent event,float x,float y,int pointer,Actor to){
                if(pointer!=-1 || (to!=null && to.isDescendantOf(button)))return;
                if(pending!=null)button.removeAction(pending);
                pending=null;hideTip();
            }
        });
    }
    private void showTip(TextButton button,int i){
        hideTip();
        if(closed||button.getStage()!=this)return;
        tip=new Table(BrainOutClient.Skin);
        tip.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
        tip.setBackground("form-default");tip.pad(15);
        Label title=text(NAMES[i]);title.setColor(1,.8f,.25f,1);
        tip.add(title).left().row();
        Label help=text(DESC[i]);help.setWrap(true);
        tip.add(help).width(336).left().padTop(9).row();
        Label stats=text(VALUES[i]);stats.setColor(1,.8f,.25f,1);
        tip.add(stats).left().padTop(9).row();
        String cost="";
        for(int n:COST[i])cost+=(cost.isEmpty()?"":" / ")+n;
        tip.add(text("Цена   "+cost)).left().padTop(6);
        tip.pack();
        com.badlogic.gdx.math.Vector2 pos=button.localToStageCoordinates(new com.badlogic.gdx.math.Vector2(0,0));
        float y=pos.y+button.getHeight()+6;
        if(y+tip.getHeight()>getHeight())y=pos.y-tip.getHeight()-6;
        tip.setPosition(Math.max(4,Math.min(pos.x-70,getWidth()-tip.getWidth()-4)),Math.max(4,y));addActor(tip);
    }
    private void refresh(){
        hideTip();
        main.clearChildren();
        UserProfile p=BrainOutClient.ClientController.getUserProfile();
        int remaining=available(p);
        float width=Math.min(getWidth()-40,1340);
        Table content=new Table();
        main.add(text((goals?"ДОСТИЖЕНИЯ":"НАВЫКИ")+"     Получено "+earned(p)+" / 50     Свободно "+remaining+"     Вложено "+spent(p))).pad(9).row();
        if(goals){
            String[] headers={"Название достижения","Задача","Кол-во","Награда\nочков навыков"};
            float[] widths={265,Math.max(150,width-605),134,166};
            Table head=new Table();
            for(int col=0;col<4;col++){
                Label h=text(headers[col]);h.setColor(1f,.8f,.28f,1);h.setAlignment(col<2?Align.left:Align.center);
                head.add(h).width(widths[col]).padLeft(col==1?6:0).padTop(5).padBottom(10).padRight(col==1?6:0);
            }
            main.add(head).padRight(10).row();
            for(int i=0;i<GOALS.length;i++){
                int n=p.getInt(goal(i),0);
                boolean done=n>=TARGET[i]&&(i!=23||p.getInt("friends-rescue-count",0)>=3);
                Label title=text(GOALS[i]);title.setWrap(true);if(done)title.setColor(.42f,1,.65f,1);
                content.add(title).width(265).left();
                Label desc=text(CONDITIONS[i]+(i==23?"   "+p.getInt("friends-rescue-count",0)+" / 3 разных":""));
                desc.setWrap(true);content.add(desc).width(Math.max(150,width-605)).pad(6).left();
                Label count=text(n+" / "+TARGET[i]);count.setAlignment(Align.center);content.add(count).width(134);
                Label reward=text("+"+POINTS[i]);reward.setAlignment(Align.center);content.add(reward).width(166).row();
            }
        }else{
            float card=Math.min(176,Math.max(75,(width-345)/5));
            Table rows=new Table();
            for(int t=3;t>=0;t--){
                Table row=new Table();
                row.add(text("ТИР "+(t+1)+(t==0?"":"\n"+Math.min(2,complete(p,t-1))+" / 2"))).width(60);
                for(int i=START[t];i<START[t+1];i++){
                    final int k=i;
                    TextButton btn=button("",()->{selected=k;confirm=false;message="";refresh();});
                    bindTip(btn,i);btn.clearChildren();
                    btn.add(art(i)).size(card-12,(card-12)/3).row();
                    Label title=text(NAMES[i]);title.setFontScale(Math.min(1,(card-8)/title.getPrefWidth()));
                    btn.add(title).row();
                    Label rank=text(level(p,i)+" / "+COST[i].length);
                    if(!open(p,i)){
                        btn.getChildren().first().setColor(.42f,.44f,.47f,1);
                        title.setColor(.6f,.63f,.66f,1);
                    }
                    if(level(p,i)>0)rank.setColor(.4f,1,.65f,1);
                    if(i==selected)title.setColor(1,.76f,.25f,1);
                    btn.add(rank);row.add(btn).size(card,(card-12)/3+51).pad(2);
                }
                rows.add(row).pad(4).row();
            }
            content.add(rows);
            int i=selected,n=level(p,i);
            float w=Math.min(285,Math.max(215,width-card*5-120));
            Table side=new Table();
            side.add(art(i)).size(w,w/3).row();
            side.add(text(NAMES[i])).pad(8).row();
            Label desc=text(DESC[i]);desc.setWrap(true);desc.setAlignment(Align.center);
            side.add(desc).width(w).padBottom(10).row();
            side.add(text(VALUES[i])).row();
            String cost="";
            for(int c:COST[i])cost+=(cost.isEmpty()?"":" / ")+c;
            side.add(text("Цена  "+cost)).pad(6).row();
            boolean max=n==COST[i].length;
            String reason=max?"Максимум":!open(p,i)?(i>=13&&level(p,27-i)>0?"Уже выбран другой":"Нужны 2 навыка тира "+tier(i)):
                remaining<COST[i][n]?"Не хватает очков":"Улучшить за "+COST[i][n];
            TextButton buy=button(reason,()->request("buy"));
            buy.setDisabled(max||!open(p,i)||remaining<COST[i][n]);
            side.add(buy).width(w).height(40).row();
            side.add(text("Баланс  "+balance+" руб.")).pad(8).row();
            TextButton reset=button(confirm?"Подтвердить сброс":"Сброс за 20 000 руб.",()->{
                if(confirm)request("reset");else{confirm=true;refresh();}
            });
            reset.setDisabled(spent(p)==0);
            side.add(reset).width(w).height(40);
            content.add(side).padLeft(10);
        }
        ScrollPane scroll=new ScrollPane(content,BrainOutClient.Skin,"scroll-default");
        scroll.setFadeScrollBars(false);main.add(scroll).expand().fill().pad(8).row();setScrollFocus(scroll);
        Label note=text(!message.isEmpty()?message:goals?"Каждая награда выдаётся один раз":
            "Для следующего тира прокачай два навыка предыдущего до максимума. Супернавык можно выбрать один.");
        note.setWrap(true); note.setAlignment(Align.center); main.add(note).width(width).row();
        main.add(button("Назад",this::pop)).size(240,40).pad(8);
    }
}
