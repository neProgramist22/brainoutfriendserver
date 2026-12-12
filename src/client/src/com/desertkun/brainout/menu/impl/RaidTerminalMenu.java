package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.*;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.content.Content;
import com.desertkun.brainout.menu.Menu;
import com.desertkun.brainout.client.SocialController;
import org.json.*;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.desertkun.brainout.content.components.IconComponent;
import com.desertkun.brainout.content.OwnableContent;
import com.desertkun.brainout.content.instrument.InstrumentSkin;
import com.desertkun.brainout.content.shop.PlayerSkinSlotItem;

public class RaidTerminalMenu extends Menu {
    private final boolean casino;
    private Table panel;
    private String ticket="";
    private boolean busy;
    private Table reelArea, results;
    private Table overlay, overlayCenter;
    public static boolean casinoOpen() {
        com.desertkun.brainout.gs.GameState state = BrainOutClient.getInstance().topState();
        return state != null && state.topMenu() instanceof RaidTerminalMenu && ((RaidTerminalMenu)state.topMenu()).casino;
    }
    private void batchResult(JSONObject data, boolean cases) {
        renderReply(data);
        results = new Table();
        results.setFillParent(true);
        results.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.enabled);
        Table summary = new Table(BrainOutClient.Skin);
        summary.setBackground("form-gray");
        results.add(summary).pad(8);
        addActor(results);
        JSONArray outcomes = data.getJSONArray("outcomes");
        if (cases) {
            label(summary, "Итоги 10 прокрутов"); summary.row();
            Table strip = new Table();
            strip.setName("case-rewards");
            for (int i=0; i<outcomes.length(); i++) {
                String id = outcomes.getJSONObject(i).getString("prize");
                Table card = new Table(BrainOutClient.Skin);
                card.setName(id);
                card.setBackground("form-gray");
                Table icon = preview(BrainOutClient.ContentMgr.get(id)); icon.setClip(true);
                card.add(icon).size(140,64).row();
                Label name = new Label(title(id), BrainOutClient.Skin,"title-small");
                name.setWrap(true); card.add(name).width(138);
                strip.add(card).width(148).fillY().pad(2);
            }
            ScrollPane scroll = new ScrollPane(strip, BrainOutClient.Skin,"scroll-default");
            scroll.setScrollingDisabled(false,true);
            scroll.setFadeScrollBars(false);
            summary.add(scroll).width(Math.min(800,getWidth()-48)).height(160).row();
            setScrollFocus(scroll);
            playSound(MenuSound.contentOwned);
        } else {
        label(summary,"Итоги 10 прокрутов"); summary.row();
        for (int i=0;i<outcomes.length();i++) {
            JSONObject roll = outcomes.getJSONObject(i);
            String reward = roll.optString("prize");
            int matches=Integer.bitCount(roll.getInt("reels"));
            int won=matches==1?2:matches==2?4:0;
            label(summary,(i+1)+". "+(reward.isEmpty() ? (won>0 ? "+"+won+" жет." : "мимо") : "контейнер: "+title(reward)));
            summary.row();
            if (!reward.isEmpty()) pending.add(reward);
        }
        }
        button(summary,"Назад", this::closeResults);
        busy = false;
        showNextPrize();
    }
    private void closeResults() { if (results != null) { results.remove(); results = null; } }
    private boolean prizesBusy() { return showingPrize || !pending.isEmpty(); }
    private final java.util.ArrayDeque<String> pending=new java.util.ArrayDeque<>();
    private boolean showingPrize;
    static Table preview(Content content) {
        Table tile=new Table();
        if(content==null)return tile;
        IconComponent icon=content.getComponent(IconComponent.class);
        if(content instanceof InstrumentSkin && ((InstrumentSkin)content).getSlotItem()!=null) {
            InstrumentSkin skin = (InstrumentSkin) content;
            com.desertkun.brainout.data.instrument.InstrumentInfo info = new com.desertkun.brainout.data.instrument.InstrumentInfo();
            info.instrument = skin.getSlotItem().getInstrument();
            info.skin = skin;
            if (info.instrument.getComponentFrom(com.desertkun.brainout.content.components.InstrumentAnimationComponent.class) != null) {
                com.desertkun.brainout.menu.ui.InstrumentIcon model = new com.desertkun.brainout.menu.ui.InstrumentIcon(info,.58f,false);
                model.init();
                tile.add(model).size(112,42);
                return tile;
            }
        }
        if(icon!=null && icon.getIcon()!=null){
            tile.add(new Image(icon.getIcon())).maxSize(100,58).pad(2);
        } else if(content instanceof PlayerSkinSlotItem){
            Content skin=((PlayerSkinSlotItem)content).getSkin();
            IconComponent portrait=skin==null?null:skin.getComponent(IconComponent.class);
            if(portrait!=null && portrait.getIcon()!=null)tile.add(new Image(portrait.getIcon())).size(48);
        }
        return tile;
    }
    private void showNextPrize(){
        if(showingPrize || pending.isEmpty())return;
        showingPrize=true;
        String id=pending.remove();
        Table card=new Table(BrainOutClient.Skin);card.setBackground("form-gray");
        card.add(preview(BrainOutClient.ContentMgr.get(id))).pad(8).row();
        label(card,"Получен контейнер");card.row();
        label(card,title(id));card.row();
        label(card,"Откройте на складе контейнеров");card.pack();
        card.setPosition((getWidth()-card.getWidth())/2,getHeight()-card.getHeight()-12);
        addActor(card);playSound(MenuSound.contentOwned);
        card.addAction(Actions.sequence(Actions.alpha(0),Actions.fadeIn(.18f),Actions.delay(1.7f),Actions.fadeOut(.22f),
            Actions.run(()->{card.remove();showingPrize=false;showNextPrize();})));
    }
    public static final class Collection extends Menu {
        private enum Category {
            SUIT("Костюм"), HELMET("Шлем"), PRIMARY("Основное оружие"), SECONDARY("Вторичное оружие"),
            OTHER("Прочее");
            final String title;
            Category(String title) { this.title = title; }

            static Category of(OwnableContent item) {
                if (item instanceof PlayerSkinSlotItem) return SUIT;
                if (item.getID().startsWith("sl-msk-")) return HELMET;
                if (item instanceof InstrumentSkin) {
                    com.desertkun.brainout.content.shop.InstrumentSlotItem instrument = ((InstrumentSkin)item).getSlotItem();
                    if (instrument != null && instrument.getSlot() != null) {
                        switch (instrument.getSlot().getID()) {
                            case "slot-primary": return PRIMARY;
                            case "slot-secondary": return SECONDARY;
                        }
                    }
                }
                return OTHER;
            }
        }

        private enum Filter {
            ALL("Все"), OWNED("В коллекции"), LOCKED("Закрыты");
            final String title;
            Filter(String title) { this.title=title; }
        }
        private Filter filter = Filter.ALL;
        private final java.util.EnumMap<Filter,TextButton> filters = new java.util.EnumMap<>(Filter.class);

        private Table playerPreview() {
            Table area = new Table();
            com.desertkun.brainout.client.states.CSGame game = BrainOutClient.ClientController
                .getState(com.desertkun.brainout.client.states.CSGame.class);
            if (game == null) return area;
            com.desertkun.brainout.data.active.PlayerData body = game.getPlayerData();
            if (body == null) return area;
            com.desertkun.brainout.data.components.PlayerAnimationComponentData anim =
                body.getComponent(com.desertkun.brainout.data.components.PlayerAnimationComponentData.class);
            if (anim == null || anim.getSkeleton() == null) return area;
            Label caption = new Label("", BrainOutClient.Skin,"title-small");
            caption.setWrap(true); caption.setAlignment(com.badlogic.gdx.utils.Align.center);
            com.desertkun.brainout.menu.ui.UIAnimation model = new com.desertkun.brainout.menu.ui.UIAnimation(anim.getContentComponent().getAnimation()) {
                final com.badlogic.gdx.math.Vector2 offset=new com.badlogic.gdx.math.Vector2(), size=new com.badlogic.gdx.math.Vector2();
                final com.badlogic.gdx.math.Vector2 stagePos=new com.badlogic.gdx.math.Vector2();
                final com.badlogic.gdx.utils.FloatArray vertices=new com.badlogic.gdx.utils.FloatArray();
                @Override public void act(float delta) {
                    com.esotericsoftware.spine.Skeleton live=anim.getSkeleton(), copy=getSkeleton();
                    if (live.getSkin()!=copy.getSkin()) copy.setSkin(live.getSkin());
                    for (int i=0;i<live.getBones().size;i++) {
                        com.esotericsoftware.spine.Bone from=live.getBones().get(i), to=copy.getBones().get(i);
                        to.setPosition(from.getX(),from.getY()); to.setRotation(from.getRotation());
                        to.setScale(from.getScaleX(),from.getScaleY());
                    }
                    for (int i=0;i<live.getSlots().size;i++) {
                        com.esotericsoftware.spine.attachments.Attachment part=live.getSlots().get(i).getAttachment();
                        copy.getSlots().get(i).setAttachment(part instanceof com.esotericsoftware.spine.attachments.SkeletonAttachment ? null : part);
                    }
                    copy.setPosition(0,0); copy.updateWorldTransform();
                    copy.getBounds(offset,size,vertices);
                    if (!(size.x>0 && size.y>0)) return;
                    float scale=Math.min((getWidth()-8)/size.x,Math.min(360,getHeight()-8)/size.y);
                    com.esotericsoftware.spine.Bone root=copy.getRootBone();
                    float x=root.getX(), y=root.getY();
                    root.setScale(root.getScaleX()*scale,root.getScaleY()*scale);
                    localToStageCoordinates(stagePos.set(0,0));
                    copy.setPosition(stagePos.x+getWidth()/2-x-(offset.x+size.x/2-x)*scale,
                                     stagePos.y+getHeight()/2-y-(offset.y+size.y/2-y)*scale);
                    copy.updateWorldTransform();
                    if(anim.getSkin()!=null)caption.setText(anim.getSkin().getTitle().get());
                }
            };
            float width=Math.min(320,getWidth()*.28f);
            area.add(model).size(width,400).row();
            area.add(caption).width(width).padTop(6).row();

            com.desertkun.brainout.components.PlayerOwnerComponent poc =
                body.getComponent(com.desertkun.brainout.components.PlayerOwnerComponent.class);

            if (poc != null)
            {
                Table weapons = new Table();
                int primaries = 0;

                for (com.desertkun.brainout.data.consumable.ConsumableRecord record :
                        poc.getConsumableContainer().getData().values())
                {
                    if (!(record.getItem() instanceof com.desertkun.brainout.content.consumable.impl.InstrumentConsumableItem))
                        continue;

                    com.desertkun.brainout.data.instrument.InstrumentData data =
                        ((com.desertkun.brainout.content.consumable.impl.InstrumentConsumableItem) record.getItem())
                            .getInstrumentData();

                    if (data == null)
                        continue;

                    com.desertkun.brainout.content.instrument.Instrument instrument = data.getInstrument();

                    if (instrument == null || instrument.getSlot() == null)
                        continue;

                    String slot = instrument.getSlot().getID();

                    if ("slot-primary".equals(slot))
                    {
                        if (primaries >= 2) continue;
                        primaries++;
                    }
                    else if (!"slot-secondary".equals(slot) &&
                             !"slot-melee".equals(slot) &&
                             !"slot-special".equals(slot))
                    {
                        continue;
                    }

                    com.desertkun.brainout.content.Skin skin = data.getInfo().skin;
                    boolean custom = skin != null && instrument.getSlotItem() != null &&
                        skin != instrument.getSlotItem().getDefaultSkin();

                    com.desertkun.brainout.content.Content iconSource = custom ? skin : instrument;
                    com.desertkun.brainout.content.components.IconComponent icon =
                        iconSource.getComponent(com.desertkun.brainout.content.components.IconComponent.class);

                    if (icon == null || icon.getIcon() == null)
                    {
                        icon = instrument.getComponent(com.desertkun.brainout.content.components.IconComponent.class);
                    }

                    Table row = new Table();

                    if (icon != null && icon.getIcon() != null)
                    {
                        row.add(new Image(icon.getIcon())).size(56, 20).padRight(6);
                    }

                    row.add(new Label(instrument.getTitle().get(), BrainOutClient.Skin, "title-small")).left();

                    if (custom && !skin.getTitle().get().equalsIgnoreCase(instrument.getTitle().get()))
                    {
                        row.add(new Label(skin.getTitle().get(), BrainOutClient.Skin, "title-yellow"))
                            .left().padLeft(6);
                    }

                    weapons.add(row).left().row();

                    if (weapons.getChildren().size >= 8) break;
                }

                if (weapons.getChildren().size > 0)
                {
                    area.add(weapons).width(width).left().padTop(10);
                }
            }

            return area;
        }

        private Category category = Category.SUIT;
        private com.badlogic.gdx.utils.Array<OwnableContent> pool;
        private Table rows;
        private Label status;
        private Label progress;
        private ScrollPane pane;
        private final java.util.EnumMap<Category,TextButton> tabs = new java.util.EnumMap<>(Category.class);

        @Override protected TextureRegion getBackground() { return BrainOutClient.getRegion("bg-ingame"); }
        @Override protected MenuAlign getMenuAlign() { return MenuAlign.fill; }
        @Override public boolean lockInput() { return true; }
        @Override public boolean escape() { pop(); return true; }

        public Table createUI() {
            com.desertkun.brainout.online.UserProfile starter = new com.desertkun.brainout.online.UserProfile();
            pool = BrainOutClient.ContentMgr.queryContent(OwnableContent.class, c -> {
                boolean melee = c instanceof InstrumentSkin &&
                    ((InstrumentSkin) c).getSlotItem() != null &&
                    ((InstrumentSkin) c).getSlotItem().getSlot() != null &&
                    "slot-melee".equals(((InstrumentSkin) c).getSlotItem().getSlot().getID());

                boolean hasDefaultSkin = c instanceof InstrumentSkin &&
                    ((InstrumentSkin) c).getSlotItem() != null &&
                    ((InstrumentSkin) c).getSlotItem().getInstrument().getDefaultSkin() == c;

                boolean special = c instanceof InstrumentSkin &&
                    ((InstrumentSkin) c).getSlotItem() != null &&
                    ((InstrumentSkin) c).getSlotItem().getSlot() != null &&
                    "slot-special".equals(((InstrumentSkin) c).getSlotItem().getSlot().getID());

                boolean guitar = special &&
                    ("sl-spc-guitar".equals(((InstrumentSkin) c).getSlotItem().getID()) ||
                        "sl-spc-electro-guitar".equals(((InstrumentSkin) c).getSlotItem().getID()));

                // ножи и гитары доступны всем, поэтому не отсеиваем их как "стартовые"
                if (melee || guitar)
                {
                    return !hasDefaultSkin;
                }

                return !starter.hasItem(c) && !hasDefaultSkin && !special &&
                    validPlayerSkin(c) &&
                    (c instanceof PlayerSkinSlotItem ||
                        c instanceof InstrumentSkin && ((InstrumentSkin) c).getSlotItem() != null ||
                        c.getID().startsWith("sl-msk-"));
            });
            pool.sort((a,b) -> a.getTitle().get().compareToIgnoreCase(b.getTitle().get()));
            Table window = new Table(BrainOutClient.Skin), sidebar = new Table();
            window.pad(16);
            window.add(new Label("Коллекция скинов", BrainOutClient.Skin,"title-medium")).colspan(3).pad(8).row();
            rows = new Table(BrainOutClient.Skin);
            rows.top().left();
            pane = new ScrollPane(rows, BrainOutClient.Skin, "scroll-default");
            pane.setScrollingDisabled(true, false);
            pane.setFadeScrollBars(false);
            pane.setForceScroll(false, true);
            progress = new Label("", BrainOutClient.Skin,"title-small");
            status = new Label("", BrainOutClient.Skin,"title-small");
            sidebar.top();
            for (Category tab : Category.values()) {
                TextButton button = new TextButton(tab.title, BrainOutClient.Skin,"button-checkable");
                button.setProgrammaticChangeEvents(false);
                button.addListener(new ChangeListener() { public void changed(ChangeEvent event, Actor actor) {
                    category = tab; refresh();
                }});
                tabs.put(tab, button);
                sidebar.add(button).fillX().height(40).pad(2).row();
            }
            Table filterBar = new Table();
            for (Filter value : Filter.values()) {
                TextButton tab = new TextButton(value.title,BrainOutClient.Skin,"button-checkable");
                tab.setProgrammaticChangeEvents(false);
                tab.addListener(new ChangeListener(){ public void changed(ChangeEvent event,Actor actor){
                    filter=value; refresh();
                }});
                filters.put(value,tab); filterBar.add(tab).pad(2);
            }
            window.add(filterBar).colspan(3).padBottom(4).row();
            window.add(sidebar).top().padRight(10);
            window.add(pane).width(Math.min(520, getWidth() * 0.42f)).expandY().fillY();
            window.add(playerPreview()).padLeft(16).top().expandY().fillY().row();
            window.add(progress).pad(4);
            window.add(status).pad(4).row();
            TextButton close = new TextButton("Назад", BrainOutClient.Skin,"button-default");
            close.addListener(new ChangeListener() { public void changed(ChangeEvent e, Actor a) { pop(); }});
            window.add(close).fillX().height(36);
            refresh();
            return window;
        }

        private static final java.util.HashSet<String> COLLAPSED_GROUPS = new java.util.HashSet<>();

        private boolean validPlayerSkin(OwnableContent c) {
            if (!(c instanceof PlayerSkinSlotItem)) return true;

            String title = c.getTitle().get();

            if (title == null || title.startsWith("ITEM_") || title.startsWith("SLOT_") ||
                title.startsWith("CASE_")) return false;

            com.desertkun.brainout.content.components.IconComponent icon =
                c.getComponent(com.desertkun.brainout.content.components.IconComponent.class);

            if (icon != null && icon.hasIcon("icon")) return true;

            com.desertkun.brainout.content.PlayerSkin skin = ((PlayerSkinSlotItem) c).getSkin();

            if (skin != null) {
                com.desertkun.brainout.content.components.IconComponent skinIcon =
                    skin.getComponent(com.desertkun.brainout.content.components.IconComponent.class);
                if (skinIcon != null && skinIcon.hasIcon("icon")) return true;
            }

            return false;
        }

        private String groupKey(OwnableContent c) {
            if (c instanceof InstrumentSkin) {
                com.desertkun.brainout.content.shop.InstrumentSlotItem item =
                    ((InstrumentSkin) c).getSlotItem();
                if (item != null && item.getCategory() != null) {
                    String slot = item.getSlot() != null ? item.getSlot().getID() : "";
                    return slot + ":" + item.getCategory();
                }
            }
            if (c instanceof PlayerSkinSlotItem && Category.of(c) == Category.SUIT) {
                return "skin:" + SkinGroups.of(c.getID());
            }
            return "_other";
        }

        private String groupTitle(OwnableContent c) {
            if (c instanceof PlayerSkinSlotItem && Category.of(c) == Category.SUIT)
                return SkinGroups.of(c.getID());

            if (c instanceof InstrumentSkin) {
                com.desertkun.brainout.content.shop.InstrumentSlotItem item =
                    ((InstrumentSkin) c).getSlotItem();
                if (item != null && item.getSlot() != null) {
                    String slot = item.getSlot().getID();
                    String category = item.getCategory();

                    if ("slot-primary".equals(slot)) {
                        if ("assault".equals(category)) return "ШТУРМОВЫЕ ВИНТОВКИ";
                        if ("submachine".equals(category)) return "ПИСТОЛЕТЫ-ПУЛЕМЁТЫ";
                        if ("shotgun".equals(category)) return "ДРОБОВИКИ";
                        if ("sniper".equals(category)) return "СНАЙПЕРСКИЕ ВИНТОВКИ";
                        return "ПРОЧЕЕ ОРУЖИЕ";
                    }
                    if ("slot-secondary".equals(slot)) return "ПИСТОЛЕТЫ";
                    if ("slot-melee".equals(slot)) return "НОЖИ";
                    if ("slot-special".equals(slot)) {
                        if (item.getID().toLowerCase().contains("guitar")) return "ГИТАРЫ";
                        return "СПЕЦСРЕДСТВА";
                    }
                }
                return "ПРОЧЕЕ";
            }
            return "ПРОЧЕЕ";
        }

        private void refresh() {
            rows.clearChildren();
            status.setText("");
            int total = 0, owned = 0;
            for (Filter value : Filter.values()) filters.get(value).setChecked(value==filter);
            for (Category tab : Category.values()) tabs.get(tab).setChecked(tab==category);

            java.util.LinkedHashMap<String, java.util.List<OwnableContent>> groups =
                new java.util.LinkedHashMap<>();
            java.util.Map<String, String> titles = new java.util.HashMap<>();

            for(OwnableContent c:pool){
                if (Category.of(c) != category) continue;
                total++;
                com.desertkun.brainout.online.UserProfile profile =
                    BrainOutClient.ClientController.getUserProfile();
                boolean unlocked=profile != null && profile.hasItem(c);
                if (unlocked) owned++;
                if ((filter==Filter.OWNED && !unlocked) || (filter==Filter.LOCKED && unlocked)) continue;
                String key = groupKey(c);
                groups.computeIfAbsent(key, k -> new java.util.ArrayList<>()).add(c);
                if (!titles.containsKey(key)) titles.put(key, groupTitle(c));
            }

            int visible=0;
            java.util.List<java.util.Map.Entry<String, java.util.List<OwnableContent>>> entries =
                new java.util.ArrayList<>(groups.entrySet());

            if (category == Category.SUIT) {
                entries.sort(new java.util.Comparator<java.util.Map.Entry<String, java.util.List<OwnableContent>>>() {
                    @Override
                    public int compare(java.util.Map.Entry<String, java.util.List<OwnableContent>> a,
                                       java.util.Map.Entry<String, java.util.List<OwnableContent>> b) {
                        return Integer.compare(SkinGroups.order(titles.get(a.getKey())),
                            SkinGroups.order(titles.get(b.getKey())));
                    }
                });
            }

            for (java.util.Map.Entry<String, java.util.List<OwnableContent>> group : entries) {
                boolean instrumentGroup = group.getValue().get(0) instanceof InstrumentSkin;
                boolean skinGroup = group.getKey().startsWith("skin:");

                if (instrumentGroup || skinGroup) {
                    final String key = group.getKey();
                    boolean collapsed = COLLAPSED_GROUPS.contains(key);
                    TextButton header = new TextButton((collapsed ? "[+] " : "[-] ") + titles.get(key),
                        BrainOutClient.Skin, "button-default");
                    header.addListener(new ChangeListener() { public void changed(ChangeEvent event, Actor actor) {
                        if (!COLLAPSED_GROUPS.remove(key)) COLLAPSED_GROUPS.add(key);
                        refresh();
                    }});
                    rows.add(header).colspan(3).fillX().padTop(6).row();
                    if (collapsed) continue;
                }
                for (OwnableContent c : group.getValue()) {
                    visible++;
                    com.desertkun.brainout.online.UserProfile profile =
                        BrainOutClient.ClientController.getUserProfile();
                    boolean unlocked=profile != null && profile.hasItem(c);
                    rows.add(preview(c)).width(Math.min(146, getWidth() * .16f)).height(68);
                    Label title = new Label(c.getTitle().get(), BrainOutClient.Skin, "title-small");
                    title.setWrap(true);
                    rows.add(title).width(Math.min(215, getWidth() * .19f)).left().pad(3);
                    if(unlocked){
                        TextButton equip=new TextButton("Надеть",BrainOutClient.Skin,"button-default");
                        equip.addListener(new ChangeListener(){ public void changed(ChangeEvent event,Actor actor){
                            BrainOutClient.SocialController.sendRequest("friends_equip_skin",new JSONObject().put("skin",c.getID()),new SocialController.RequestCallback(){
                                public void success(JSONObject reply){Gdx.app.postRunnable(()->status.setText("Надето: "+c.getTitle().get()));}
                                public void error(String reason){Gdx.app.postRunnable(()->status.setText(reason));}
                            });
                        }});
                        rows.add(equip).width(120).left().pad(3).row();
                    }else rows.add(new Label("Закрыт",BrainOutClient.Skin,"title-small")).width(120).left().pad(3).row();
                }
            }
            if (visible == 0 && groups.isEmpty()) rows.add(new Label(filter==Filter.OWNED ? "Пока нет открытых скинов" : filter==Filter.LOCKED ? "Нет закрытых скинов" : "В этой категории пока нет скинов", BrainOutClient.Skin, "title-small")).pad(12);
            progress.setText("Открыто " + owned + " / " + total);
            pane.setScrollY(0);
            pane.updateVisualScroll();
        }
    }
    void buyCase(String caseId, CaseShopMenu shop) {
        if (busy) return;
        busy = true;
        JSONObject a = new JSONObject().put("op","choose_case").put("casino",casino).put("ticket",ticket).put("case",caseId);
        BrainOutClient.SocialController.sendRequest("raid_terminal", a, new SocialController.RequestCallback() {
            public void success(JSONObject reply) {
                Gdx.app.postRunnable(() -> {
                    busy = false;
                    shop.pop();
                    animate(reply, true);
                });
            }
            public void error(String reason) {
                Gdx.app.postRunnable(() -> {
                    busy = false;
                    shop.setStatus(reason);
                });
            }
        });
    }

    private Table openOverlay() {
        closeOverlay();

        overlay = new Table();
        overlay.setFillParent(true);
        overlay.setTouchable(Touchable.enabled);

        Image dim = new Image(BrainOutClient.Skin.getDrawable("form-dark-blue"));
        dim.setColor(0f, 0f, 0f, 0.72f);
        dim.setFillParent(true);
        overlay.addActor(dim);

        overlayCenter = new Table();
        overlayCenter.setFillParent(true);
        overlayCenter.center();
        overlay.addActor(overlayCenter);

        addActor(overlay);
        return overlayCenter;
    }

    private void closeOverlay() {
        if (overlay != null) {
            overlay.remove();
            overlay = null;
            overlayCenter = null;
        }
        busy = false;
    }

    private TextButton overlayBack() {
        TextButton back = new TextButton("Назад", BrainOutClient.Skin, "button-default");
        back.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                closeOverlay();
            }
        });
        return back;
    }

    private void showCaseRoulette(JSONObject data) {
        renderReply(data);

        Table center = openOverlay();
        Table window = new Table(BrainOutClient.Skin);
        window.setBackground("form-gray");
        window.pad(14);

        window.add(new Label("РУЛЕТКА КЕЙСОВ", BrainOutClient.Skin, "title-medium"))
            .colspan(2).pad(6).row();

        final String prize = data.getString("prize");
        com.badlogic.gdx.utils.Array<com.desertkun.brainout.content.gamecase.Case> pool =
            BrainOutClient.ContentMgr.queryContent(com.desertkun.brainout.content.gamecase.Case.class,
                c -> !prize.equals(c.getID()) && !"case-secret".equals(c.getID()));
        pool.shuffle();
        if (pool.size > 19) pool.truncate(19);
        com.desertkun.brainout.content.gamecase.Case targetCase =
            BrainOutClient.ContentMgr.get(prize, com.desertkun.brainout.content.gamecase.Case.class);
        if (targetCase != null) pool.add(targetCase);
        pool.shuffle();

        final int count = pool.size;
        int target = 0;
        final float width = 148, speed = 9;
        float viewWidth = Math.min(880, getWidth() - 90);

        Table viewport = new Table();
        viewport.setClip(true);
        window.add(viewport).width(viewWidth).height(102).row();

        Label marker = new Label("^", BrainOutClient.Skin, "title-yellow");
        window.add(marker).padTop(-2).row();

        final Label result = new Label("Крутим...", BrainOutClient.Skin, "title-small");
        window.add(result).pad(6).row();

        TextButton back = overlayBack();
        window.add(back).width(190).height(42).padTop(6).row();

        center.add(window).center();

        Table[] cards = new Table[count];
        for (int i = 0; i < count; i++) {
            com.desertkun.brainout.content.gamecase.Case item = pool.get(i);
            if (prize.equals(item.getID())) target = i;

            Table card = new Table(BrainOutClient.Skin);
            card.setBackground("form-gray");
            Table icon = preview(item);
            icon.setClip(true);
            card.add(icon).size(width - 10, 60).row();
            Label name = new Label(title(item.getID()), BrainOutClient.Skin, "title-small");
            name.setEllipsis(true);
            card.add(name).width(width - 10);
            card.setSize(width - 2, 96);
            viewport.addActor(card);
            cards[i] = card;
        }

        final float cruise = com.badlogic.gdx.math.MathUtils.random(1f, 3f);
        final float atBrake = speed * cruise;
        final float finish = target + count * (float) Math.ceil((atBrake + 8 - target) / count);
        final float brake = 2 * (finish - atBrake) / speed;

        viewport.addAction(new com.badlogic.gdx.scenes.scene2d.Action() {
            float elapsed;
            int lastTick = -1;

            public boolean act(float dt) {
                elapsed += dt;
                float t = Math.min(brake, Math.max(0, elapsed - cruise));
                float pos = elapsed < cruise ? elapsed * speed : atBrake + speed * t * (1 - t / (2 * brake));

                for (int i = 0; i < count; i++) {
                    float offset = i - pos;
                    offset -= count * (float) Math.floor(offset / count + .5f);
                    cards[i].setPosition((viewport.getWidth() - width) / 2 + offset * width, 3);
                }

                int tick = Math.round(pos);
                if (tick != lastTick) {
                    playSound(MenuSound.select);
                    lastTick = tick;
                }

                if (elapsed < cruise + brake + .7f) return false;

                busy = false;
                result.setText("Выпал контейнер: " + title(prize));
                back.setVisible(true);
                return true;
            }
        });
    }

    private void showSlotSpin(JSONObject data) {
        renderReply(data);

        Table center = openOverlay();
        Table window = new Table(BrainOutClient.Skin);
        window.setBackground("form-gray");
        window.pad(18);

        window.add(new Label("КАЗИК · КРУТКА", BrainOutClient.Skin, "title-medium"))
            .colspan(2).pad(6).row();

        Table balance = new Table(BrainOutClient.Skin);
        balance.setBackground("form-default");
        balance.add(new Label(data.getString("rub") + " РУБ.", BrainOutClient.Skin, "title-small"))
            .pad(8).left().expandX();
        balance.add(new Label("ЖЕТОНЫ: " + data.getString("tokens"), BrainOutClient.Skin, "title-yellow"))
            .pad(8).right();
        window.add(balance).colspan(2).width(420).row();

        Table reels = new Table(BrainOutClient.Skin);
        int mask = data.optInt("reels", 0);

        for (int i = 0; i < 3; i++) {
            Table reel = new Table(BrainOutClient.Skin);
            reel.setBackground("form-default");
            reel.setClip(true);
            reels.add(reel).size(108).pad(7);

            Actor symbol = seven();
            reel.add(symbol).size(76);

            final boolean filled = (mask & (1 << i)) != 0;
            symbol.addAction(Actions.sequence(
                Actions.repeat(4 + i * 2, Actions.sequence(
                    Actions.moveTo(16, 112),
                    Actions.moveTo(16, -48, .1f))),
                Actions.moveTo(16, 16),
                Actions.visible(filled),
                Actions.run(() -> playSound(MenuSound.select))));
        }

        window.add(reels).colspan(2).padTop(8).row();

        int matches = Integer.bitCount(mask);
        String text = matches == 0 ? "Мимо" :
            matches == 1 ? "Выигрыш: +2 жетона" :
            matches == 2 ? "Выигрыш: +4 жетона" : "Джекпот!";

        Label result = new Label(text, BrainOutClient.Skin, "title-small");
        window.add(result).colspan(2).pad(6).row();

        TextButton back = overlayBack();
        window.add(back).colspan(2).width(190).height(42).padTop(6).row();

        center.add(window).center();

        window.addAction(Actions.sequence(Actions.delay(1.35f), Actions.run(() -> {
            busy = false;
        })));
    }

    private void showCase10(JSONObject data) {
        renderReply(data);

        Table center = openOverlay();
        Table window = new Table(BrainOutClient.Skin);
        window.setBackground("form-gray");
        window.pad(10);

        window.add(new Label("10 КЕЙСОВ", BrainOutClient.Skin, "title-medium"))
            .colspan(2).pad(4).row();

        JSONArray outcomes = data.getJSONArray("outcomes");
        final int total = outcomes.length();
        final int[] done = {0};

        float viewWidth = Math.min(920, getWidth() - 100);
        float width = 64;

        Table rows = new Table(BrainOutClient.Skin);
        Table backHolder = new Table(BrainOutClient.Skin);
        final Label result = new Label("Крутим 10 кейсов...", BrainOutClient.Skin, "title-small");

        for (int rowIndex = 0; rowIndex < total; rowIndex++) {
            final String prize = outcomes.getJSONObject(rowIndex).optString("prize", "");
            com.badlogic.gdx.utils.Array<com.desertkun.brainout.content.gamecase.Case> pool =
                BrainOutClient.ContentMgr.queryContent(com.desertkun.brainout.content.gamecase.Case.class,
                    c -> !prize.equals(c.getID()) && !"case-secret".equals(c.getID()));
            pool.shuffle();
            if (pool.size > 17) pool.truncate(17);

            com.desertkun.brainout.content.gamecase.Case targetCase =
                BrainOutClient.ContentMgr.get(prize, com.desertkun.brainout.content.gamecase.Case.class);
            if (targetCase != null) pool.add(targetCase);
            pool.shuffle();

            final int count = pool.size;
            int target = 0;

            Table row = new Table(BrainOutClient.Skin);
            Table viewport = new Table();
            viewport.setClip(true);
            row.add(viewport).width(viewWidth).height(46).row();
            row.add(new Label("^", BrainOutClient.Skin, "title-yellow")).padTop(-5);

            Table[] cards = new Table[count];
            for (int i = 0; i < count; i++) {
                com.desertkun.brainout.content.gamecase.Case item = pool.get(i);
                if (prize.equals(item.getID())) target = i;

                Table card = new Table(BrainOutClient.Skin);
                card.setBackground("form-gray");
                Table icon = preview(item);
                icon.setClip(true);
                card.add(icon).size(width - 8, 34);
                card.setSize(width - 2, 42);
                viewport.addActor(card);
                cards[i] = card;
            }

            final float speed = 9;
            final float cruise = com.badlogic.gdx.math.MathUtils.random(0.7f, 2.2f);
            final float atBrake = speed * cruise;
            final float finish = target + count * (float) Math.ceil((atBrake + 6 - target) / count);
            final float brake = 2 * (finish - atBrake) / speed;

            viewport.addAction(new com.badlogic.gdx.scenes.scene2d.Action() {
                float elapsed;
                int lastTick = -1;

                public boolean act(float dt) {
                    elapsed += dt;
                    float t = Math.min(brake, Math.max(0, elapsed - cruise));
                    float pos = elapsed < cruise ? elapsed * speed : atBrake + speed * t * (1 - t / (2 * brake));

                    for (int i = 0; i < count; i++) {
                        float offset = i - pos;
                        offset -= count * (float) Math.floor(offset / count + .5f);
                        cards[i].setPosition((viewport.getWidth() - width) / 2 + offset * width, 2);
                    }

                    int tick = Math.round(pos);
                    if (tick != lastTick) {
                        lastTick = tick;
                    }

                    if (elapsed < cruise + brake + .5f) return false;

                    if (++done[0] >= total) {
                        busy = false;
                        result.setText("Получено контейнеров: " + total);
                    }
                    return true;
                }
            });

            rows.add(row).padBottom(1).row();
        }

        TextButton back = overlayBack();
        backHolder.add(result).expandX().left().pad(4);
        backHolder.add(back).width(170).height(40);

        window.add(rows).row();
        window.add(backHolder).fillX().padTop(4).row();

        center.add(window).center();
    }

    private void animate(JSONObject data, boolean box) {
        if (box) {
            showCaseRoulette(data);
        } else {
            showSlotSpin(data);
        }
    }

    @Override
    protected TextureRegion getBackground() {
        return casino ? BrainOutClient.getRegion("bg-freeplay") : null;
    }

    @Override
    protected MenuAlign getMenuAlign() {
        return MenuAlign.center;
    }

    public RaidTerminalMenu(boolean casino){this.casino=casino;}
    public Table createUI(){
        if (casino && panel != null) return panel;
        panel=new Table(BrainOutClient.Skin);
        Gdx.app.postRunnable(()->send("list")); return panel;
    }
    private void label(Table t,String text){t.add(new Label(text,BrainOutClient.Skin,"title-small")).pad(4);}
    private void button(Table t,String text,Runnable run){
        TextButton b=new TextButton(text,BrainOutClient.Skin,"button-default");
        b.addListener(new ChangeListener(){public void changed(ChangeEvent e,Actor a){run.run();}});
        t.add(b).pad(3);
    }
    private String title(String id){Content c=BrainOutClient.ContentMgr.get(id);return c==null?id:c.getTitle().get();}
    private void send(String op){
        if(busy)return;
        if(prizesBusy() && (op.equals("spin")||op.equals("spin10")||op.equals("case")||op.equals("case10"))) return;
        busy=true;
        JSONObject a=new JSONObject().put("op",op).put("casino",casino).put("ticket",ticket);
        if (op.equals("checkout")) a.put("items", saleLines());
        BrainOutClient.SocialController.sendRequest("raid_terminal",a,new SocialController.RequestCallback(){
            public void success(JSONObject reply){Gdx.app.postRunnable(()->{if (op.equals("case10")) {busy=false; showCase10(reply);} else if (casino && reply.has("outcomes")) batchResult(reply,false); else if (op.equals("checkout")) {playSound(MenuSound.itemSold); pop();} else if(casino && reply.has("reels")) animate(reply, reply.has("prize")); else if(casino && reply.has("prize")) animate(reply,true); else {busy=false;renderReply(reply);}});}
            public void error(String reason){Gdx.app.postRunnable(()->{busy=false; panel.clearChildren();if (op.equals("case") || op.equals("case10")) {
                label(panel,reason.equals("Недостаточно жетонов.") || reason.equals("Недостаточно средств.") ? "Недостаточно жетонов" : reason);
                panel.row(); button(panel,"Назад",()->send("list")); return;
            }
            label(panel,reason);panel.row();button(panel,"Обновить",()->send("list"));button(panel,"Закрыть",()->pop());});}
        });
    }
    private JSONArray inventory;
    private final java.util.Map<Integer, Integer> selected = new java.util.HashMap<>();
    private JSONArray saleLines() {
        JSONArray lines = new JSONArray();
        for (int i = 0; i < inventory.length(); i++) {
            JSONObject r = inventory.getJSONObject(i);
            Integer count = selected.get(r.getInt("id"));
            if (count != null) lines.put(new JSONObject().put("record", r.getInt("id"))
                .put("content", r.getString("content")).put("amount", count));
        }
        return lines;
    }

    private void move(JSONObject row, boolean fromCart, int quantity) {
        int id = row.getInt("id");
        int count = selected.getOrDefault(id, 0) + (fromCart ? -quantity : quantity);
        if (count == 0) selected.remove(id); else selected.put(id, count);
        playSound(MenuSound.select);
        drawSale();
    }

    private void addCard(Table grid, JSONObject row, boolean fromCart, int quantity, float width) {
        Table card = new Table(BrainOutClient.Skin);
        card.setBackground("form-default");
        card.pad(3);

        Content content = BrainOutClient.ContentMgr.get(row.getString("content"));
        Table art = new Table();
        if (content instanceof com.desertkun.brainout.content.instrument.Instrument && !content.hasComponent(IconComponent.class)) {
            com.desertkun.brainout.content.instrument.Instrument weapon = (com.desertkun.brainout.content.instrument.Instrument)content;
            if (weapon.getSlotItem() != null)
                com.desertkun.brainout.utils.ContentImage.RenderInstrument(art, weapon, weapon.getSlotItem().getDefaultSkin());
        } else if (content != null && (!content.hasComponent(IconComponent.class) ||
                   content.getComponent(IconComponent.class).getIcon() != null)) {
            com.desertkun.brainout.utils.ContentImage.RenderImage(content, art, quantity);
        }
        card.add(art).size(64, 48).expand().center().row();

        Table footer = new Table(BrainOutClient.Skin);
        footer.add(new Label("×" + quantity, BrainOutClient.Skin, "title-small")).left().expandX();
        if (row.optBoolean("held"))
            footer.add(new Label("В РУКАХ", BrainOutClient.Skin, "title-small")).right();
        card.add(footer).fillX();

        long unitPrice = row.optLong("price", 0);
        if (unitPrice > 0) {
            com.badlogic.gdx.scenes.scene2d.ui.Container<Label> price =
                new com.badlogic.gdx.scenes.scene2d.ui.Container<>(
                    new Label(unitPrice + " руб.", BrainOutClient.Skin, "title-small"));
            price.setFillParent(true);
            price.top().right().pad(3);
            price.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
            card.addActor(price);
        }

        card.addListener(new com.badlogic.gdx.scenes.scene2d.utils.ClickListener() {
            public void clicked(com.badlogic.gdx.scenes.scene2d.InputEvent event, float x, float y) {
                if (busy) return;
                if (quantity == 1 || !(Gdx.input.isKeyPressed(com.badlogic.gdx.Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(com.badlogic.gdx.Input.Keys.SHIFT_RIGHT))) move(row, fromCart, quantity);
                else pushMenu(new AmountMenu(quantity, quantity) {
                    public void approve(int amount) { move(row, fromCart, amount); }
                    public void cancel() {}
                });
            }
        });
        grid.add(card).width(width).height(width).pad(3);
    }

    private ScrollPane inventoryPane(Table grid) {
        grid.top().left();
        ScrollPane pane = new ScrollPane(grid, BrainOutClient.Skin, "scroll-default");
        pane.setScrollingDisabled(true, false);
        pane.setFadeScrollBars(false);
        return pane;
    }

    private float bagScroll, cartScroll;
    private ScrollPane bagPane, cartPane;
    private void drawSale() {
        if (bagPane != null) {
            bagScroll = bagPane.getScrollY();
            cartScroll = cartPane.getScrollY();
        }
        panel.clearChildren();
        Table layout = new Table();
        panel.add(layout).pad(8);
        layout.add(new Label("Продажа", BrainOutClient.Skin, "title-medium")).colspan(2).pad(6).row();

        float side = Math.min(460, (getWidth() - 60) / 2f);
        int columns = 4;
        float width = (side - 16) / columns - 6;
        Table bag = new Table(), cart = new Table();
        int left = 0, right = 0;
        java.math.BigInteger total = java.math.BigInteger.ZERO;
        for (int i = 0; i < inventory.length(); i++) {
            JSONObject r = inventory.getJSONObject(i);
            int staged = selected.getOrDefault(r.getInt("id"), 0);
            int available = r.getInt("amount") - staged;
            if (available > 0) {
                addCard(bag, r, false, available, width);
                if (++left % columns == 0) bag.row();
            }
            if (staged > 0) {
                addCard(cart, r, true, staged, width);
                if (++right % columns == 0) cart.row();
                total = total.add(java.math.BigInteger.valueOf((long) r.getInt("price") * staged));
            }
        }
        bagPane = inventoryPane(bag); cartPane = inventoryPane(cart);
        float height = Math.max(300, getHeight() - 270);

        Table bagBox = new Table(BrainOutClient.Skin);
        bagBox.setBackground("form-gray");
        Table bagHead = new Table(BrainOutClient.Skin);
        bagHead.setBackground("form-dark-blue");
        Label bagTitle = new Label("ИНВЕНТАРЬ", BrainOutClient.Skin, "title-medium");
        bagTitle.setAlignment(com.badlogic.gdx.utils.Align.center);
        bagHead.add(bagTitle).expandX().pad(6);
        bagBox.add(bagHead).fillX().row();
        bagBox.add(bagPane).size(side - 12, height - 38).pad(6);

        Table cartBox = new Table(BrainOutClient.Skin);
        cartBox.setBackground("form-gray");
        Table cartHead = new Table(BrainOutClient.Skin);
        cartHead.setBackground("form-dark-blue");
        Label cartTitle = new Label("К ПРОДАЖЕ", BrainOutClient.Skin, "title-medium");
        cartTitle.setAlignment(com.badlogic.gdx.utils.Align.center);
        cartHead.add(cartTitle).expandX().pad(6);
        cartBox.add(cartHead).fillX().row();
        cartBox.add(cartPane).size(side - 12, height - 38).pad(6);

        layout.add(bagBox).size(side, height).padRight(8);
        layout.add(cartBox).size(side, height).row();
        layout.add(new Label("Клик — продать или вернуть, Shift + клик — выбрать количество", BrainOutClient.Skin, "title-small")).colspan(2).pad(3).row();

        TextButton close = new TextButton("Закрыть", BrainOutClient.Skin, "button-default");
        close.addListener(new ChangeListener() { public void changed(ChangeEvent event, Actor actor) { if (!busy) pop(); } });
        TextButton confirm = new TextButton(
            selected.isEmpty() ? "Подтвердить продажу" : "Продать за " + total + " руб.",
            BrainOutClient.Skin, "button-default");
        confirm.setDisabled(selected.isEmpty());
        confirm.addListener(new ChangeListener() {
            public void changed(ChangeEvent event, Actor actor) { if (!selected.isEmpty()) send("checkout"); }
        });
        Table buttons = new Table();
        buttons.add(close).width(170).height(52).padRight(8);
        buttons.add(confirm).expandX().fillX().height(52);
        layout.add(buttons).colspan(2).fillX().padTop(4).row();

        layout.pack();
        bagPane.layout(); cartPane.layout();
        bagPane.setScrollY(bagScroll); cartPane.setScrollY(cartScroll);
        bagPane.updateVisualScroll(); cartPane.updateVisualScroll();
    }

    @Override public boolean lockInput() { return true; }

    @Override public boolean escape() {
        if (overlay != null) { closeOverlay(); return true; }
        if (results != null) { closeResults(); return true; }
        pop();
        return true;
    }
    private com.badlogic.gdx.scenes.scene2d.Actor seven() {
        com.badlogic.gdx.graphics.g2d.TextureRegion region = BrainOutClient.getRegion("casino-seven");
        if (region != null) return new Image(region);
        return new Label("7", BrainOutClient.Skin, "title-medium");
    }

    private void teleportTo(String to) {
        JSONObject args = new JSONObject().put("to", to);
        BrainOutClient.SocialController.sendRequest("friends_teleport", args, new SocialController.RequestCallback() {
            public void success(JSONObject reply) {
                Gdx.app.postRunnable(() -> pop());
            }
            public void error(String reason) {
                Gdx.app.postRunnable(() -> pushMenu(new com.desertkun.brainout.menu.popups.AlertPopup(reason)));
            }
        });
    }

    private TextButton styledButton(Table parent, String text, String style, Runnable action)
    {
        TextButton button = new TextButton(text, BrainOutClient.Skin, style);
        button.addListener(new ChangeListener()
        {
            @Override
            public void changed(ChangeEvent event, Actor actor)
            {
                action.run();
            }
        });
        parent.add(button).growX().height(44).padTop(4).row();
        return button;
    }

    private void renderReply(JSONObject data){
        ticket = data.getString("ticket");
        panel.clearChildren();

        if (!casino) { selected.clear(); inventory = data.getJSONArray("rows"); drawSale(); return; }

        Table layout = new Table(BrainOutClient.Skin);
        layout.pad(10);

        layout.add(new Label("КАЗИК", BrainOutClient.Skin, "title-medium")).colspan(2).pad(6).row();

        Table machine = new Table(BrainOutClient.Skin);
        machine.align(com.badlogic.gdx.utils.Align.top);

        Label machineTitle = new Label("АВТОМАТ", BrainOutClient.Skin, "title-small");
        machineTitle.setAlignment(com.badlogic.gdx.utils.Align.center);
        machine.add(new com.desertkun.brainout.menu.ui.BorderActor(machineTitle, 192))
            .fillX().row();

        Table body = new Table(BrainOutClient.Skin);
        body.setBackground("form-gray");
        body.pad(10);

        Table reels = new Table(BrainOutClient.Skin);
        int mask = data.optInt("reels", 0);

        for (int i = 0; i < 3; i++) {
            Table slot = new Table(BrainOutClient.Skin);
            slot.setBackground("form-default");
            if ((mask & (1 << i)) != 0) slot.add(seven()).size(32);
            reels.add(slot).size(55).pad(3);
        }

        reelArea = new Table();
        reelArea.add(reels);
        body.add(reelArea).row();

        machine.add(body).width(230).padTop(4).row();

        Table right = new Table(BrainOutClient.Skin);
        right.align(com.badlogic.gdx.utils.Align.top);

        Label balanceTitle = new Label("БАЛАНС", BrainOutClient.Skin, "title-yellow");
        balanceTitle.setAlignment(com.badlogic.gdx.utils.Align.center);
        right.add(new com.desertkun.brainout.menu.ui.BorderActor(balanceTitle, 192)).fillX().row();

        Table balance = new Table(BrainOutClient.Skin);
        balance.setBackground("form-gray");
        balance.add(new Label(data.getString("rub") + " РУБ.", BrainOutClient.Skin, "title-medium"))
            .pad(8).left();
        balance.add(new Label("ЖЕТОНЫ: " + data.getString("tokens"), BrainOutClient.Skin, "title-yellow"))
            .pad(8).right().row();
        right.add(balance).width(360).row();

        styledButton(right, "Крутка - 100 рублей", "button-checkable-green", () -> send("spin"));
        styledButton(right, "Крутка х10 - 1000 рублей", "button-default", () -> send("spin10"));
        styledButton(right, "Купить случайный кейс - 10 жетонов", "button-default", () -> send("case"));
        styledButton(right, "Купить 10 случайных кейсов - 100 жетонов", "button-default", () -> send("case10"));
        styledButton(right, "Купить кейс на выбор - 100 жетонов", "button-default",
            () -> pushMenu(new CaseShopMenu(this)));

        layout.add(machine).top().pad(8);
        layout.add(right).top().pad(8).row();

        Table bottom = new Table(BrainOutClient.Skin);
        bottom.add().expandX();

        TextButton stash = new TextButton("НА СКЛАД", BrainOutClient.Skin, "button-default");
        stash.addListener(new ChangeListener()
        {
            @Override
            public void changed(ChangeEvent event, Actor actor)
            {
                teleportTo("stash");
            }
        });
        bottom.add(stash).width(160).height(42).padRight(8);

        TextButton close = new TextButton("Закрыть", BrainOutClient.Skin, "button-default");
        close.addListener(new ChangeListener()
        {
            @Override
            public void changed(ChangeEvent event, Actor actor)
            {
                pop();
            }
        });
        bottom.add(close).width(170).height(42);

        layout.add(bottom).colspan(2).fillX().padTop(8).row();

        panel.add(layout);
    }
}