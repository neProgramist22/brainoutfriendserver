package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.Array;
import com.desertkun.brainout.content.gamecase.Case;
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
    private Table panel;
    private String ticket="";
    private boolean busy;
    private Table results;
    private Table overlay, overlayCenter;
    public static boolean casinoOpen() {
        com.desertkun.brainout.gs.GameState state = BrainOutClient.getInstance().topState();
        return state != null && state.topMenu() instanceof RaidTerminalMenu;
    }
    private void batchResult(JSONObject data) {
        renderReply(data);
        results = new Table();
        results.setFillParent(true);
        results.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.enabled);
        Table summary = new Table(BrainOutClient.Skin);
        summary.setBackground("form-gray");
        results.add(summary).pad(8);
        addActor(results);
        JSONArray outcomes = data.getJSONArray("outcomes");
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
        button(summary,"Крутить ещё", () -> { if (!busy) { closeResults(); send("spin10"); } });
        summary.row();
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
        Table card=new Table(BrainOutClient.Skin);
        TextureRegion plate=BrainOutClient.getRegion("label-ownable");
        if(plate!=null) card.setBackground(new com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable(plate));
        else card.setBackground("form-gray");
        Label header=new Label("ПОЛУЧЕН КЕЙС",BrainOutClient.Skin,"title-messages-white");
        card.add(header).padTop(14).row();
        card.add(preview(BrainOutClient.ContentMgr.get(id))).height(78).row();
        Label name=new Label(title(id),BrainOutClient.Skin,"title-messages-white");
        name.setAlignment(com.badlogic.gdx.utils.Align.center);
        name.setEllipsis(true);
        card.add(name).width(310).padBottom(10);
        card.setSize(336,160);
        card.setPosition((getWidth()-336)/2,getHeight()-164);
        card.setTouchable(Touchable.disabled);
        card.setTransform(true);
        card.setOrigin(168,80);
        addActor(card);
        playSound(MenuSound.contentOwned);
        card.addAction(Actions.sequence(Actions.alpha(0),Actions.scaleTo(.86f,.86f),
            Actions.parallel(Actions.fadeIn(.18f),Actions.scaleTo(1,1,.28f,com.badlogic.gdx.math.Interpolation.swingOut)),
            Actions.delay(1.45f),Actions.fadeOut(.22f),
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
            ALL("Все"), OWNED("В наличии"), LOCKED("Закрыты");
            final String title;
            Filter(String title) { this.title=title; }
        }
        private Filter filter = Filter.OWNED;
        private final java.util.EnumMap<Filter,TextButton> filters = new java.util.EnumMap<>(Filter.class);

        private final Table previewHolder=new Table();
        private void refreshPreview(){
            previewHolder.clearChildren();
            previewHolder.add(playerPreview());
        }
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
                        row.add(new Image(new com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable(icon.getIcon()), com.badlogic.gdx.utils.Scaling.fit)).size(56, 24).padRight(6);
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

                // Include locked melee variants and guitars in the gallery.
                if (c.getID().equals("sl-skin-jacket") || c.getID().matches("sl-skin-protect[23]?")) return false;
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
            refreshPreview();
            window.add(previewHolder).padLeft(16).top().expandY().fillY().row();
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

        private String chosen(OwnableContent item) {
            if (item instanceof InstrumentSkin) {
                InstrumentSkin skin=(InstrumentSkin)item;
                return InstrumentSkin.localMelee(item) ? "friends-melee" : skin.getSlotItem().getID()+"-skin";
            }
            return item instanceof PlayerSkinSlotItem ? "friends-suit" : "friends-head";
        }
        private boolean wearing(OwnableContent item) {
            return item.getID().equals(BrainOutClient.ClientController.getUserProfile().getSelection(chosen(item)));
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

            com.desertkun.brainout.online.UserProfile profile =
                BrainOutClient.ClientController.getUserProfile();
            for(OwnableContent c:pool){
                if (Category.of(c) != category) continue;
                total++;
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
                    boolean unlocked=profile != null && profile.hasItem(c);
                    rows.add(preview(c)).width(Math.min(146, getWidth() * .16f)).height(68);
                    Label title = new Label(c.getTitle().get(), BrainOutClient.Skin, "title-small");
                    title.setWrap(true);
                    rows.add(title).width(Math.min(215, getWidth() * .19f)).left().pad(3);
                    if(unlocked){
                        final boolean remove=wearing(c);
                        TextButton equip=new TextButton(remove?"Снять":"Надеть",BrainOutClient.Skin,"button-default");
                        equip.addListener(new ChangeListener(){ public void changed(ChangeEvent event,Actor actor){
                            BrainOutClient.SocialController.sendRequest("friends_equip_skin",new JSONObject().put("skin",c.getID()).put("remove",remove),new SocialController.RequestCallback(){
                                public void success(JSONObject reply){Gdx.app.postRunnable(()->{
                                    BrainOutClient.ClientController.getUserProfile().setSelection(chosen(c),remove?null:c.getID());
                                    float scroll=pane.getScrollY();
                                    refresh();refreshPreview();pane.setScrollY(scroll);pane.updateVisualScroll();
                                    status.setText(remove?"Стандартный скин":"Надето: "+c.getTitle().get());
                                });}
                                public void error(String reason){Gdx.app.postRunnable(()->status.setText(reason));}
                            });
                        }});
                        Table actions=new Table();
                        if(remove) actions.add(new Label("Надето",BrainOutClient.Skin,"title-small")).row();
                        actions.add(equip).width(120);
                        rows.add(actions).width(120).left().pad(3).row();
                    }else rows.add(new Label("Закрыт",BrainOutClient.Skin,"title-small")).width(120).left().pad(3).row();
                }
            }
            if (visible == 0 && groups.isEmpty()) rows.add(new Label(filter==Filter.OWNED ? "Пока нет открытых скинов" : filter==Filter.LOCKED ? "Нет закрытых скинов" : "В этой категории пока нет скинов", BrainOutClient.Skin, "title-small")).pad(12);
            progress.setText("Открыто " + owned + " / " + total);
            pane.setScrollY(0);
            pane.updateVisualScroll();
        }
    }
    boolean isBusy() {
        return busy;
    }

    void buyCase(String caseId, CaseShopMenu shop) {
        if (busy) return;
        busy = true;
        JSONObject a = new JSONObject().put("op","choose_case").put("casino",true).put("ticket",ticket).put("case",caseId);
        BrainOutClient.SocialController.sendRequest("raid_terminal", a, new SocialController.RequestCallback() {
            public void success(JSONObject reply) {
                Gdx.app.postRunnable(() -> {
                    busy = false;
                    shop.pop();
                    showCaseRoulette(reply);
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
        busy = true;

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
        back.setVisible(false);
        back.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (!busy) closeOverlay();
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
                c -> !prize.equals(c.getID()) && !"case-secret".equals(c.getID()) && !"case-5year".equals(c.getID()));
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
        TextButton again = new TextButton("Крутить ещё",BrainOutClient.Skin,"button-default");
        again.setVisible(false);
        again.addListener(new ChangeListener() {
            public void changed(ChangeEvent event,Actor actor){
                if (!busy) { closeOverlay(); send(data.has("reels")?"spin":"case"); }
            }
        });
        window.add(again).width(190).height(42).padTop(6).row();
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
                pending.add(prize);
                showNextPrize();
                again.setVisible(true);
                result.setText("Выпал контейнер: " + title(prize));
                back.setVisible(true);
                return true;
            }
        });
    }

    private com.badlogic.gdx.graphics.Texture details;
    private Image detail(int x,int y,int width,int height) {
        if(details==null) details=new com.badlogic.gdx.graphics.Texture(Gdx.files.classpath("raid/details.png"));
        return new Image(new TextureRegion(details,x,y,width,height));
    }

    @Override public void onRelease() {
        super.onRelease();
        if(details!=null) { details.dispose(); details=null; }
    }

    private void showSlotSpin(JSONObject data) {
        renderReply(data);
        Table center=openOverlay();
        Table window=new Table(BrainOutClient.Skin);
        window.setBackground("form-gray");
        window.pad(18);
        int mask=data.getInt("reels");
        Label heading=new Label("*   К А З И К   *",BrainOutClient.Skin,"title-medium");
        heading.setColor(1,.78f,.36f,1);
        window.add(heading).padBottom(10).row();
        Table lamps=new Table();
        for(int i=0;i<23;i++){
            Image bulb=detail(0,0,6,6);
            final int offset=i;
            bulb.addAction(new com.badlogic.gdx.scenes.scene2d.Action(){
                float time;
                public boolean act(float dt){
                    time+=dt;
                    boolean on=time<2.8f ? ((int)(time*9)+offset)%4<2 :
                        mask==7 ? ((int)(time*6)%2==0) : offset%2==0;
                    bulb.setColor(on?1:.36f,on?.77f:.32f,on?.28f:.23f,1);
                    return false;
                }
            });
            lamps.add(bulb).size(12,5).pad(5);
        }
        window.add(lamps).row();
        Table balance=new Table(BrainOutClient.Skin);
        balance.setBackground("form-default");
        balance.add(new Label(data.getString("rub")+" РУБ.",BrainOutClient.Skin,"title-small")).expandX().left().pad(9);
        balance.add(new Label("ЖЕТОНЫ: "+data.getString("tokens"),BrainOutClient.Skin,"title-yellow")).right().pad(9);
        window.add(balance).growX().pad(6).row();
        Table reels=new Table();
        float finish=0;
        for(int i=0;i<3;i++){
            Table housing=new Table(BrainOutClient.Skin);
            housing.setBackground("form-default");
            reels.add(housing).pad(6);
            Table reel=new Table();
            reel.setClip(true);
            housing.add(reel).size(144,148).pad(6);
            Image paper=detail(100,48,144,148);
            paper.setBounds(0,0,144,148);
            reel.addActor(paper);
            Image seven=detail(0,80,76,76);
            seven.setSize(98,98);
            reel.addActor(seven);
            final boolean filled=(mask & (1<<i))!=0;
            final float seconds=1.35f+.48f*i+(i==2 && (mask&3)==3?.47f:0);
            finish=seconds;
            final float distance=(5+i*2)*224+(filled?0:112);
            seven.addAction(new com.badlogic.gdx.scenes.scene2d.Action(){
                float elapsed;
                public boolean act(float dt){
                    elapsed+=dt;
                    float t=Math.min(1,elapsed/seconds);
                    float offset=distance*(1-(1-t)*(1-t));
                    seven.setPosition(23,25+112-(offset+112)%224);
                    if(t<1)return false;
                    seven.setPosition(23,25);
                    seven.setVisible(filled);
                    playSound(MenuSound.select);
                    return true;
                }
            });
        }
        window.add(reels).row();
        Label result=new Label("Крутим...",BrainOutClient.Skin,"title-yellow");
        window.add(result).height(42).row();
        Table buttons=new Table();
        String[] names={"Крутить ещё","Крутка х10","Назад"};
        for(int i=0;i<3;i++){
            final int index=i;
            TextButton button=new TextButton(names[i],BrainOutClient.Skin,"button-default");
            button.addListener(new ChangeListener(){
                public void changed(ChangeEvent event,Actor actor){
                    if(busy)return;
                    closeOverlay();
                    if(index<2)send(index==0?"spin":"spin10");
                }
            });
            buttons.add(button).size(158,44).pad(5);
        }
        buttons.setVisible(false);
        window.add(buttons);
        center.add(window);
        int hits=Integer.bitCount(mask);
        window.addAction(Actions.sequence(Actions.delay(finish+.04f),Actions.run(()->{
            result.setText(hits==3?"ДЖЕКПОТ!":hits==2?"+4 жетона":hits==1?"+2 жетона":"Мимо");
            if(!data.has("prize")) { busy=false; buttons.setVisible(true); }
        }),Actions.delay(.8f),Actions.run(()->{
            if(data.has("prize"))showCaseRoulette(data);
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
        TextButton back = overlayBack();

        float viewWidth = Math.min(920, getWidth() - 100);
        float width = 64;

        Table rows = new Table(BrainOutClient.Skin);
        Table backHolder = new Table(BrainOutClient.Skin);
        final Label result = new Label("Крутим 10 кейсов...", BrainOutClient.Skin, "title-small");

        Array<Case> candidates = BrainOutClient.ContentMgr.queryContent(Case.class,
            item -> !"case-secret".equals(item.getID()) && !"case-5year".equals(item.getID()));
        for (int rowIndex = 0; rowIndex < total; rowIndex++) {
            final String prize = outcomes.getJSONObject(rowIndex).optString("prize", "");
            Array<Case> pool = new Array<>(candidates.size);
            for (Case candidate : candidates)
                if (!prize.equals(candidate.getID())) pool.add(candidate);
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
                public boolean act(float dt) {
                    elapsed += dt;
                    float t = Math.min(brake, Math.max(0, elapsed - cruise));
                    float pos = elapsed < cruise ? elapsed * speed : atBrake + speed * t * (1 - t / (2 * brake));

                    for (int i = 0; i < count; i++) {
                        float offset = i - pos;
                        offset -= count * (float) Math.floor(offset / count + .5f);
                        cards[i].setPosition((viewport.getWidth() - width) / 2 + offset * width, 2);
                    }

                    if (elapsed < cruise + brake + .5f) return false;

                    pending.add(prize);
                    showNextPrize();
                    if (++done[0] >= total) {
                        busy = false;
                        back.setVisible(true);
                        result.setText("Получено контейнеров: " + total);
                    }
                    return true;
                }
            });

            rows.add(row).padBottom(1).row();
        }

        backHolder.add(result).expandX().left().pad(4);
        backHolder.add(back).width(170).height(40);

        window.add(rows).row();
        window.add(backHolder).fillX().padTop(4).row();

        center.add(window).center();
    }

    @Override
    protected TextureRegion getBackground() {
        return BrainOutClient.getRegion("bg-freeplay");
    }

    @Override
    protected MenuAlign getMenuAlign() {
        return MenuAlign.center;
    }

    public Table createUI(){
        if (panel != null) return panel;
        panel=new Table(BrainOutClient.Skin);
        Gdx.app.postRunnable(()->send("list")); return panel;
    }
    private void label(Table t,String text){t.add(new Label(text,BrainOutClient.Skin,"title-small")).pad(4);}
    private void button(Table t,String text,Runnable run){
        TextButton b=new TextButton(text,BrainOutClient.Skin,"button-default");
        b.addListener(new ChangeListener(){public void changed(ChangeEvent e,Actor a){run.run();}});
        t.add(b).pad(3);
    }
    private String title(String id){Content c=BrainOutClient.ContentMgr.get(id);return c instanceof Case ? ((Case)c).displayName() : c==null?id:c.getTitle().get();}
    private void send(String op){
        if(busy)return;
        if(prizesBusy() && (op.equals("spin")||op.equals("case")||op.equals("case10"))) return;
        busy=true;
        JSONObject a=new JSONObject().put("op",op).put("casino",true).put("ticket",ticket);
        BrainOutClient.SocialController.sendRequest("raid_terminal",a,new SocialController.RequestCallback(){
            public void success(JSONObject reply) {
                Gdx.app.postRunnable(() -> {
                    if (op.equals("case10")) showCase10(reply);
                    else if (reply.has("outcomes")) batchResult(reply);
                    else if (reply.has("reels")) showSlotSpin(reply);
                    else if (reply.has("prize")) showCaseRoulette(reply);
                    else {
                        busy = false;
                        renderReply(reply);
                    }
                });
            }
            public void error(String reason){Gdx.app.postRunnable(()->{busy=false; panel.clearChildren();if (op.equals("case") || op.equals("case10")) {
                label(panel,reason.equals("Недостаточно жетонов.") || reason.equals("Недостаточно средств.") ? "Недостаточно жетонов" : reason);
                panel.row(); button(panel,"Назад",()->send("list")); return;
            }
            label(panel,reason);panel.row();button(panel,"Назад",()->send("list"));});}
        });
    }
    @Override public boolean lockInput() { return true; }

    @Override public boolean escape() {
        if (busy) return true;
        if (overlay != null) { closeOverlay(); return true; }
        if (results != null) { closeResults(); return true; }
        pop();
        return true;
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
                if (!busy) action.run();
            }
        });
        parent.add(button).growX().height(44).padTop(4).row();
        return button;
    }

    private void renderReply(JSONObject data){
        ticket = data.getString("ticket");
        panel.clearChildren();

        Table layout = new Table(BrainOutClient.Skin);
        layout.pad(10);

        layout.add(new Label("КАЗИК", BrainOutClient.Skin, "title-medium")).pad(6).row();

        Table right = new Table(BrainOutClient.Skin);
        right.align(com.badlogic.gdx.utils.Align.center);

        Table balance = new Table(BrainOutClient.Skin);
        balance.add(new Label(data.getString("rub") + " РУБ.", BrainOutClient.Skin, "title-medium"))
            .pad(8).left();
        balance.add(new Label("ЖЕТОНЫ: " + data.getString("tokens"), BrainOutClient.Skin, "title-yellow"))
            .pad(8).right().row();
        right.add(balance).width(360).row();

        styledButton(right, "Крутка - 500 рублей", "button-checkable-green", () -> send("spin"));
        styledButton(right, "Крутка х10 - 5000 рублей", "button-default", () -> send("spin10"));
        styledButton(right, "Получить случайный кейс - 20 жетонов", "button-default", () -> send("case"));
        styledButton(right, "Получить 10 случайных кейсов - 200 жетонов", "button-default", () -> send("case10"));
        styledButton(right, "Выбрать кейс - 100 жетонов", "button-default",
            () -> pushMenu(new CaseShopMenu(this)));

        layout.add(right).center().pad(8).row();

        Table bottom = new Table(BrainOutClient.Skin);

        TextButton stash = new TextButton("НА СКЛАД", BrainOutClient.Skin, "button-default");
        stash.addListener(new ChangeListener()
        {
            @Override
            public void changed(ChangeEvent event, Actor actor)
            {
                if (!busy) teleportTo("stash");
            }
        });
        bottom.add(stash).width(160).height(42).padRight(8);

        TextButton close = new TextButton("Закрыть", BrainOutClient.Skin, "button-default");
        close.addListener(new ChangeListener()
        {
            @Override
            public void changed(ChangeEvent event, Actor actor)
            {
                if (!busy) pop();
            }
        });
        bottom.add(close).width(170).height(42);

        layout.add(bottom).padTop(8).row();

        panel.add(layout);
    }
}