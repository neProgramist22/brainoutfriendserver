package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Scaling;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.client.SocialController;
import com.desertkun.brainout.menu.Menu;
import com.desertkun.brainout.utils.Traders;
import org.json.JSONObject;

public final class TraderMenu extends Menu {
    private final int shop;
    private Table main;
    private String ticket="",balance="",message="";
    private boolean busy,closed;
    private int confirm=-1;
    public TraderMenu(int shop){this.shop=shop;}
    protected TextureRegion getBackground(){return BrainOutClient.getRegion("bg-ingame");}
    protected MenuAlign getMenuAlign(){return MenuAlign.fill;}
    public boolean lockInput(){return true;}
    public boolean escape(){
        if(confirm>=0 && !busy){confirm=-1;refresh();}
        else pop();
        return true;
    }
    public void onRelease(){closed=true;super.onRelease();}
    private Label text(String s){return new Label(s,BrainOutClient.Skin,"title-small");}
    private Label gold(String s){Label a=text(s);a.setColor(1f,.79f,.25f,1);return a;}
    private TextButton button(String value,Runnable action){
        TextButton btn=new TextButton(value,BrainOutClient.Skin,"button-default");
        btn.addListener(new ChangeListener(){
            public void changed(ChangeEvent event,Actor actor){if(!busy)action.run();}
        });
        return btn;
    }
    public Table createUI(){
        main=new Table();
        main.add(text("Загрузка..."));
        request(-1);
        return main;
    }
    private void request(int item){
        if(busy)return;
        busy=true;
        JSONObject args=new JSONObject().put("op",item<0?"open":"buy").put("shop",shop)
            .put("item",item).put("ticket",ticket);
        BrainOutClient.SocialController.sendRequest("friends_trader",args,new SocialController.RequestCallback(){
            public void success(JSONObject result){Gdx.app.postRunnable(()->{
                if(closed)return;
                ticket=result.getString("ticket");balance=result.getString("rub");
                message=item<0?"":"Покупка в рюкзаке";
                busy=false;confirm=-1;refresh();
            });}
            public void error(String reason){Gdx.app.postRunnable(()->{
                if(closed)return;
                message=reason;busy=false;confirm=-1;refresh();
            });}
        });
    }
    private void refresh(){
        main.clearChildren();
        Table rows=new Table();
        main.add(gold(Traders.NAMES[shop])).pad(12).row();
        main.add(text("Баланс   "+balance+" руб.")).padBottom(14).row();
        String[] names={"Анаболики","Болеутоляющие","Аддералл","Ключ от квартиры","Ключ от инвентаря","Ключ от аптеки","Ключ-карта банка","Неполный ключ от бункера","Бинт","Шина","Чай","Ключ от тайника под вышкой"};
        String[] desc={"Повышают грузоподъёмность на некоторое время","Позволяют игнорировать перелом","Повышают концентрацию","","","","","Код бункера без одной цифры","Останавливает кровотечение. Два применения.","Лечит перелом.","Медленно согревает",""};
        String[] effect={"+5 кг   /   3 мин","3 мин","Подсветка клейморов   /   2 мин"};
        if(confirm>=0){
            int i=confirm;
            main.add(text(names[i]+"   "+Traders.COST[i]+" руб.")).pad(22).row();
            main.add(button("Подтвердить покупку",()->request(i))).size(310,44).row();
        }else if(!ticket.isEmpty()){
            float width=Math.min(1010,getWidth()-60);
            for(int j=0;j<Traders.ITEMS.length;j++){
                if(!Traders.sells(shop,j))continue;
                final int i=j;
                Table row=new Table(BrainOutClient.Skin);
                row.setBackground("form-default");row.pad(10,16,10,16);
                Image icon=new Image(i==11?TraderArt.icon("trader-cache"):i==10?TraderArt.tea():i==8?BrainOutClient.getRegion("icon-item-bandage"):
                    i==9?BrainOutClient.getRegion("icon-splint"):
                    i<3||i==7?TraderArt.tile(i==7?"effects":"goods",i==7?3:i):
                    BrainOutClient.getRegion("icon-keys-"+new String[]{"apartment","garage","pharm","bank"}[i-3]));
                icon.setScaling(Scaling.fit);row.add(icon).size(i<3||i==7?84:66).padLeft(i>=8?9:0).padRight(i>=8?27:18);
                Table details=new Table();details.left();details.add(gold(names[i])).left().row();
                if(!desc[i].isEmpty()){
                    Label description=text(desc[i]);description.setWrap(true);
                    details.add(description).width(width-400).left().padTop(6).row();
                }
                if(i<3||i==10){Label stat=text(i==10?"3 мин":effect[i]);stat.setColor(.5f,1,.72f,1);details.add(stat).left().padTop(6);}
                row.add(details).expandX().left();
                row.add(button("Купить   "+Traders.COST[i]+" руб.",()->{confirm=i;message="";refresh();})).size(234,44);
                rows.add(row).width(width).padBottom(6).row();
            }
            ScrollPane pane=new ScrollPane(rows,BrainOutClient.Skin,"scroll-default");
            main.add(pane).size(width+18,Math.min(rows.getPrefHeight(),getHeight()-190)).row();
            setScrollFocus(pane);
        }
        main.add(gold(message)).pad(4).row();
        main.add(button("Назад",this::escape)).size(230,40).padTop(10);
    }
}
