package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.client.SocialController;
import com.desertkun.brainout.menu.Menu;
import com.desertkun.brainout.data.active.PlayerData;
import com.desertkun.brainout.content.Levels;
import org.json.*;

public final class RankedMenu extends Menu {
    private static final String[] SETS={"АС ВАЛ   /   ТТ","САЙГА   /   BERETTA","M14   /   USP"};
    private Table main;
    private JSONObject data;
    private String phase="lobby";
    private boolean closed,confirm,joining;
    private float timer;
    private int issued,applied;
    private Label clock;
    private String layout="";
    static final class Monitor {
        Label score;
        boolean active,busy;
        int lastHp=-1;
        float timer;
    }
    private static String score(JSONObject v){
        String phase=v.getString("phase");
        return v.getString("arena").toUpperCase()+"     "+v.getInt("mine")+" : "+v.getInt("theirs")+"     "+
            (phase.equals("extra")?"ЗОМБИ  +":phase.equals("pause")?"ПАУЗА  ":"")+v.getInt("time")+" С";
    }
    static void hud(ActionPhaseMenu game,PlayerData p,float dt){
        if(p==null || p.getDimension()==null)return;
        boolean duel=p.getDimension().startsWith("duel-");
        Monitor h=game.rankedMonitor;
        if(h==null && !duel)return;
        if(h==null)game.rankedMonitor=h=new Monitor();
        final Monitor m=h;
        if(m.score==null){
            m.score=new Label("",BrainOutClient.Skin,"title-yellow");
            m.score.setAlignment(com.badlogic.gdx.utils.Align.center);game.addActor(m.score);
        }
        m.score.setBounds(0,game.getHeight()-66,game.getWidth(),34);
        m.score.setVisible(duel);
        if(duel || m.active){
            com.desertkun.brainout.data.components.HealthComponentData hp=
                p.getComponentWithSubclass(com.desertkun.brainout.data.components.HealthComponentData.class);
            if(hp!=null && (int)hp.getHealth()!=m.lastHp){
                m.lastHp=(int)hp.getHealth();
                game.updatePlayerInfo();
            }
        }
        if(duel)m.active=true;
        if(!m.active || m.busy || (m.timer-=dt)>0 || BrainOutClient.getInstance().topState().topMenu()!=game)return;
        m.busy=true;m.timer=.45f;
        BrainOutClient.SocialController.sendRequest("ranked",new JSONObject().put("op","state"),new SocialController.RequestCallback(){
            public void success(JSONObject v){Gdx.app.postRunnable(()->{
                m.busy=false;
                String phase=v.optString("phase");
                boolean done=phase.equals("lobby");
                if(done)m.active=false;
                else if(v.has("arena"))m.score.setText(score(v));
                if((done || phase.equals("select") || phase.equals("pause")) &&
                    BrainOutClient.getInstance().topState().topMenu()==game)
                    BrainOutClient.getInstance().topState().pushMenu(new RankedMenu());
            });}
            public void error(String reason){Gdx.app.postRunnable(()->{m.busy=false;m.active=false;});}
        });
    }
    protected TextureRegion getBackground(){return BrainOutClient.getRegion("bg-ingame");}
    protected MenuAlign getMenuAlign(){return MenuAlign.fill;}
    public boolean lockInput(){return true;}
    public Table createUI(){
        main=new Table();main.add(text("Загрузка..."));
        send("state",-1);return main;
    }
    @Override public void act(float dt){
        super.act(dt);
        if(!closed && !"lobby".equals(phase) && (timer-=dt)<=0){timer=.45f;send("state",-1);}
    }
    public void onRelease(){closed=true;super.onRelease();}
    public boolean escape(){
        if(confirm){confirm=false;layout="";renderData();}
        else if("queue".equals(phase)||joining)send("cancel",-1);
        else if("lobby".equals(phase))pop();
        else {confirm=true;layout="";renderData();}
        return true;
    }
    private void send(String op,int kit){
        if(closed)return;
        if("join".equals(op))joining=true;
        final int seq=++issued;
        JSONObject args=new JSONObject().put("op",op).put("kit",kit).put("round",data==null?0:data.optInt("round"));
        BrainOutClient.SocialController.sendRequest("ranked",args,new SocialController.RequestCallback(){
            public void success(JSONObject v){Gdx.app.postRunnable(()->{
                if(closed||seq<applied)return;
                applied=seq;joining=false;data=v;phase=v.getString("phase");
                if(phase.equals("fight")||phase.equals("extra")){pop();return;}
                if(phase.equals("lobby"))confirm=false;
                renderData();
            });}
            public void error(String reason){Gdx.app.postRunnable(()->{
                if(closed||seq<applied)return;
                applied=seq;joining=false;phase="lobby";main.clearChildren();main.add(text(reason)).row();
                button(main,"Назад",RankedMenu.this::pop);
            });}
        });
    }
    private Label text(String s){return new Label(s,BrainOutClient.Skin,"title-small");}
    private Label gold(String s){return new Label(s,BrainOutClient.Skin,"title-yellow");}
    private void button(Table t,String s,Runnable action){
        TextButton btn=new TextButton(s,BrainOutClient.Skin,"button-default");
        btn.addListener(new ChangeListener(){public void changed(ChangeEvent e,Actor a){action.run();}});
        t.add(btn).width(Math.min(440,getWidth()-60)).height(42).pad(3).row();
    }
    private Levels.Level rank(JSONObject v){
        return BrainOutClient.ClientController.getLevels(com.desertkun.brainout.Constants.User.LEVEL).getLevel(v.getInt("level"));
    }
    private void renderData(){
        String key=phase+":"+data.optInt("round")+":"+data.optInt("kit")+":"+confirm;
        if(!phase.equals("lobby") && layout.equals(key)){
            if(clock!=null)clock.setText(score(data));return;
        }
        layout=key;clock=null;
        main.clearChildren();
        Table t=new Table(BrainOutClient.Skin);t.setBackground("form-gray");t.pad(14);
        ScrollPane pane=new ScrollPane(t,BrainOutClient.Skin,"scroll-default");pane.setScrollingDisabled(true,false);
        main.add(pane).maxSize(getWidth()-16,getHeight()-16);setScrollFocus(pane);
        t.add(new Label("РЕЙТИНГ   /   1x1",BrainOutClient.Skin,"title-medium")).pad(8).row();
        if(data.has("board")){
            Table table=new Table();
            for(String s:new String[]{"Игрок","MMR","Победы","Поражения","Победы %"})table.add(gold(s)).pad(7);
            table.row();
            JSONArray rows=data.getJSONArray("board");
            for(int i=0;i<rows.length();i++){
                JSONObject row=rows.getJSONObject(i);
                int w=row.getInt("wins"),l=row.getInt("losses");
                Label name=text(row.optString("name"));name.setEllipsis(true);
                table.add(name).width(138).left();
                for(int n:new int[]{row.getInt("mmr"),w,l,Math.round(100f*w/Math.max(1,w+l))})table.add(text(""+n)).pad(6);
                table.row();
            }
            t.add(table).row();button(t,"Назад",()->send("state",-1));return;
        }
        if("lobby".equals(phase)||"queue".equals(phase)){
            Levels.Level level=rank(data);
            TextureRegion icon=BrainOutClient.getRegion(level.icon);
            if(icon!=null)t.add(new Image(icon)).size(48).pad(4).row();
            t.add(gold(level.name.get()+"   /   "+data.getInt("mmr")+" MMR")).pad(7).row();
            if("queue".equals(phase)){
                t.add(text("Поиск соперника...")).pad(12).row();
                button(t,"Отменить поиск",()->send("cancel",-1));return;
            }
            if(!data.optString("result").isEmpty())t.add(gold(data.optString("result"))).pad(8).row();
            t.add(text("До двух побед   /   90 секунд")).pad(6).row();
            t.add(text("Победа +25    Поражение -20    Выход -35")).pad(6).row();
            t.add(text("Новая звезда или звание   +5 000 руб.")).padBottom(12).row();
            button(t,"Найти соперника",()->send("join",-1));
            button(t,"Таблица лидеров",()->send("board",-1));
            button(t,"Назад",this::pop);
            return;
        }
        t.add(text("Соперник   "+data.optString("enemy"))).pad(5).row();
        clock=gold(score(data));t.add(clock).pad(10).row();
        if(confirm){
            button(t,"Покинуть матч   -35 MMR",()->send("leave",-1));
            button(t,"Назад",()->{confirm=false;renderData();});return;
        }
        if("pause".equals(phase))t.add(text("Ожидание переподключения")).pad(8).row();
        else{
            t.add(text(data.optString("note"))).row();
            t.add(text("Выбери набор или получи случайный")).pad(8).row();
            for(int i=0;i<3;i++){
                final int k=i;
                button(t,(i==data.optInt("kit")?"[X]   ":"")+SETS[i],()->send("kit",k));
            }
            t.add(text("150 HP   /   Бронежилет   /   Шлем   /   Нож")).pad(7).row();
        }
        button(t,"Сдаться",()->{confirm=true;renderData();});
    }
}
