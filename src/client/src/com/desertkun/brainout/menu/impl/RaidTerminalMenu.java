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
    private Table overlay, overlayCenter;
    public static boolean casinoOpen() {
        com.desertkun.brainout.gs.GameState state = BrainOutClient.getInstance().topState();
        return state != null && state.topMenu() instanceof RaidTerminalMenu;
    }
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
        float room=(getHeight()-656*Math.min(1,Math.min(getWidth()/1024f,getHeight()/680f)))/2;
        float size=overlay==null?1:Math.max(.5f,Math.min(1,room/160f));
        card.setPosition((getWidth()-336)/2,getHeight()-80-80*size);
        card.setTouchable(Touchable.disabled);
        card.setTransform(true);
        card.setOrigin(168,80);
        addActor(card);
        playSound(MenuSound.contentOwned);
        card.addAction(Actions.sequence(Actions.alpha(0),Actions.scaleTo(.86f*size,.86f*size),
            Actions.parallel(Actions.fadeIn(.18f),Actions.scaleTo(size,size,.28f,com.badlogic.gdx.math.Interpolation.swingOut)),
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
                if (item != null && item.getSlot()!=null && ("slot-primary".equals(item.getSlot().getID()) || "slot-secondary".equals(item.getSlot().getID()))) return "gun:"+item.getID();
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
                if (!titles.containsKey(key)) titles.put(key, key.startsWith("gun:") ? groupTitle(c)+" · "+((InstrumentSkin)c).getSlotItem().getTitle().get() : groupTitle(c));
            }

            int visible=0;
            java.util.List<java.util.Map.Entry<String, java.util.List<OwnableContent>>> entries =
                new java.util.ArrayList<>(groups.entrySet());

            if (entries.size()>0 && entries.get(0).getKey().startsWith("gun:")) entries.sort(java.util.Comparator.comparing(e->titles.get(e.getKey())));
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
                    renderReply(reply);
                    pending.add(reply.getString("prize"));
                    showNextPrize();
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

    private com.badlogic.gdx.graphics.Texture pixel;

    private void showBoard(JSONObject data, String op) {
        renderReply(data);
        Table center = openOverlay();
        center.addActor(new CasinoBoard(data, op));
    }

    private final class CasinoBoard extends com.badlogic.gdx.scenes.scene2d.Group {
        private static final String GOLD="ffc750", GRAY="bab9ad", WHITE="fff5df";
        private final Array<Case> pool = BrainOutClient.ContentMgr.queryContent(Case.class,
            c -> !"case-secret".equals(c.getID()) && !"case-5year".equals(c.getID()));
        private final String op;
        private final Label status;
        private final TextButton back, repeat;
        private final Array<String> prizes = new Array<>();
        private int tokens, misses;

        CasinoBoard(JSONObject data, String op) {
            this.op=op;
            boolean single=op.equals("case"), slots=op.equals("spin10");
            setSize(1120,740);
            if(pixel==null) {
                com.badlogic.gdx.graphics.Pixmap p=new com.badlogic.gdx.graphics.Pixmap(1,1,com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
                p.setColor(1,1,1,1);p.fill();
                pixel=new com.badlogic.gdx.graphics.Texture(p);p.dispose();
            }
            box(60,42,1000,656,"686867","171819");
            box(72,54,976,632,"363738","202123");
            rect(76,58,968,70,"303133");
            for(int x:new int[]{79,1041}) for(int y:new int[]{61,669}){
                rect(x,y,9,9,"626360");rect(x+1,y+3,7,3,"161718");
            }
            for(int i=0;i<3;i++) put(detail(0,80,76,76),98+27*i,78,29,30);
            text(slots?"ИТОГИ 10 КРУТОК":single?"РУЛЕТКА КЕЙСОВ":"РУЛЕТКА КЕЙСОВ  X10",525,93,650,WHITE,true);
            text("ЖЕТОНЫ: "+data.getString("tokens"),934,93,190,GOLD,false);
            for(int x=96;x<1020;x+=20)rect(x,132,12,3,"bc9142");
            status=text("ПРОКРУТКА...",560,173,920,GOLD,false);
            rect(96,590,928,2,"444547");
            back=put(overlayBack(),260,610,204,56);
            repeat=put(new TextButton(slots?"КРУТИТЬ ЕЩЕ   5 000 РУБ.":single?
                "ЕЩЕ ОДИН   20 ЖЕТОНОВ":"ЕЩЕ 10   200 ЖЕТОНОВ",BrainOutClient.Skin,"button-checkable-green"),480,610,380,56);
            style(back,"343638","484a4c");
            style(repeat,"405e2e","567c40");
            repeat.setVisible(false);
            repeat.addListener(new ChangeListener(){
                public void changed(ChangeEvent event, Actor actor){
                    if(busy)return;
                    send(op);
                }
            });
            if(single) single(data.getString("prize"));
            else grid(data.getJSONArray("outcomes"),slots);
        }
        @Override public void act(float dt){
            super.act(dt);
            float w=RaidTerminalMenu.this.getWidth(),h=RaidTerminalMenu.this.getHeight();
            float scale=Math.min(1,Math.min(w/1024,h/680));
            setScale(scale);
            setPosition(Math.round((w-1120*scale)/2),Math.round((h-740*scale)/2));

        }
        private void style(TextButton button,String base,String hover){
            TextButton.TextButtonStyle style=new TextButton.TextButtonStyle(button.getStyle());
            com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable bg=
                new com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable(new TextureRegion(pixel));
            style.up=bg.tint(com.badlogic.gdx.graphics.Color.valueOf(base));
            style.over=bg.tint(com.badlogic.gdx.graphics.Color.valueOf(hover));
            button.setStyle(style);
        }
        private <T extends Actor> T put(T a,int x,int y,int w,int h){
            a.setBounds(x,740-y-h,w,h);addActor(a);return a;
        }
        private Image rect(int x,int y,int w,int h,String color){
            Image a=put(new Image(pixel),x,y,w,h);
            a.setColor(com.badlogic.gdx.graphics.Color.valueOf(color));return a;
        }
        private Image box(int x,int y,int w,int h,String edge,String fill){
            Image a=rect(x,y,w,h,edge);rect(x+2,y+2,w-4,h-4,fill);return a;
        }
        private Label text(String s,int x,int y,int width,String color,boolean large){
            Label l=new Label(s,BrainOutClient.Skin,large?"title-medium":"title-small");
            l.setAlignment(com.badlogic.gdx.utils.Align.center);l.setEllipsis(true);
            l.setColor(com.badlogic.gdx.graphics.Color.valueOf(color));
            return put(l,x-width/2,y-17,width,34);
        }
        private void finish(String summary){
            status.setText(summary);status.setColor(.65f,.91f,.52f,1);
            busy=false;back.setVisible(true);repeat.setVisible(true);
            for(String id:prizes)pending.add(id);
            showNextPrize();
        }
        private void grid(JSONArray rolls,boolean slots){
            for(int i=0;i<rolls.length();i++){
                JSONObject roll=rolls.getJSONObject(i);
                String id=roll.optString("prize","");
                int x=100+i%5*186,y=214+i/5*178;
                Image edge=box(x,y,176,166,"505254","282a2c");
                text((i<9?"0":"")+(i+1),x+21,y+15,40,GRAY,false);
                float stop=slots?1.65f+i*.29f:1f+i*.2f;
                if(!id.isEmpty())prizes.add(id);
                Label result=text("",x+88,y+(slots?139:140),168,WHITE,false);
                if(slots){
                    int mask=roll.getInt("reels"),hits=Integer.bitCount(mask);
                    if(hits==0)misses++;
                    if(hits<3)tokens+=hits*2;
                    for(int j=0;j<3;j++){
                        int u=x+14+j*50;
                        box(u,y+31,48,57,"101111","e3d8bd");
                        Table reel=put(new Table(),u+2,y+34,44,51);reel.setClip(true);
                        Image seven=detail(0,80,76,76),dash=new Image(pixel);
                        dash.setColor(.64f,.59f,.51f,1);
                        seven.setSize(40,40);dash.setSize(16,4);
                        reel.addActor(seven);reel.addActor(dash);
                        animate(new Actor[]{seven,dash},reel,51,false,stop-.18f*(2-j),
                            (mask&(1<<j))!=0?0:1,false);
                    }
                    if(!id.isEmpty()){
                        Table icon=put(preview(BrainOutClient.ContentMgr.get(id)),x+38,y+90,100,58);
                        icon.setTransform(true);icon.setScale(.7f);icon.moveBy(15,16);
                        icon.setVisible(false);icon.addAction(Actions.sequence(Actions.delay(stop),Actions.visible(true)));
                    }
                    result.setText(id.isEmpty()?hits==0?"МИМО":"+"+(hits*2)+" ЖЕТ.":title(id));
                    result.setColor(com.badlogic.gdx.graphics.Color.valueOf(hits==0?GRAY:GOLD));
                }else{
                    rect(x+10,y+28,156,94,"181a1b");
                    strip(id,x+10,y+28,156,94,stop,false);
                    result.setText(title(id));
                }
                result.setVisible(false);
                result.addAction(Actions.sequence(Actions.delay(stop),Actions.run(()->{
                    result.setVisible(true);playSound(MenuSound.select);
                    if(slots && !id.isEmpty())edge.setColor(com.badlogic.gdx.graphics.Color.valueOf(GOLD));
                })));
            }
            addAction(Actions.sequence(Actions.delay((slots?1.65f+(rolls.length()-1)*.29f:1f+(rolls.length()-1)*.2f)+.12f),Actions.run(()->
                finish(slots?"КЕЙСЫ: "+prizes.size+"       ЖЕТОНЫ: +"+tokens+"       ПРОМАХИ: "+misses:
                    prizes.size+" КЕЙСОВ ДОБАВЛЕНО НА СКЛАД"))));
        }
        private void single(String id){
            prizes.add(id);
            box(90,244,940,208,"505150","0d0e0f");
            float stop=com.badlogic.gdx.math.MathUtils.random(1f,3f);
            strip(id,96,250,928,196,stop,true);
            for(int i=0;i<10;i++){
                rect(540+2*i,228+3*i,40-4*i,3,GOLD);
                rect(540+2*i,465-3*i,40-4*i,3,GOLD);
            }
            addAction(Actions.sequence(Actions.delay(stop),Actions.run(()->{
                text(title(id),560,502,900,GOLD,true);
                text("ДОБАВЛЕН НА СКЛАД",560,545,900,GRAY,false);
                finish("КЕЙС ПОЛУЧЕН");
            })));
        }
        private void strip(String id,int x,int y,int w,int h,float stop,boolean large){
            Table view=put(new Table(),x,y,w,h);view.setClip(true);
            pool.shuffle();
            Array<String> ids=new Array<>();ids.add(id);
            for(Case c:pool)if(!id.equals(c.getID()) && ids.size<20)ids.add(c.getID());
            Actor[] cards=new Actor[ids.size];
            for(int i=0;i<cards.length;i++){
                Table tile=new Table();
                tile.setSize(large?188:152,large?184:90);
                tile.add(preview(BrainOutClient.ContentMgr.get(ids.get(i)))).expand().row();
                if(large){
                    Image bg=new Image(pixel);
                    bg.setSize(188,184);bg.setColor(.16f,.17f,.18f,1);tile.addActorAt(0,bg);
                    Label name=new Label(title(ids.get(i)),BrainOutClient.Skin,"title-small");
                    name.setEllipsis(true);name.setAlignment(com.badlogic.gdx.utils.Align.center);
                    tile.add(name).width(180).padBottom(22);
                    if(i==0)bg.addAction(Actions.sequence(Actions.delay(stop-.2f),Actions.color(com.badlogic.gdx.graphics.Color.valueOf("694719"),.2f)));
                }
                view.addActor(tile);cards[i]=tile;
            }
            animate(cards,view,large?196:94,large,stop,0,large);
        }
        // Work backwards from the server-selected index so frame skips cannot change the award.
        private void animate(Actor[] cards,Table view,int pitch,boolean horizontal,float stop,int winner,boolean ticks){
            view.addAction(new com.badlogic.gdx.scenes.scene2d.Action(){
                float time;
                int last=-1;
                public boolean act(float dt){
                    time+=dt;
                    float left=Math.max(0,stop-time), brake=Math.min(2,stop*.65f);
                    float remaining=9*(left<brake?left*left/(2*brake):left-brake/2);
                    if(ticks && last!=Math.round(remaining)){
                        last=Math.round(remaining);playSound(MenuSound.select);
                    }
                    for(int i=0;i<cards.length;i++){
                        Actor a=cards[i];
                        float n=i-winner+remaining;
                        n-=cards.length*(float)Math.floor(n/cards.length+.5f);
                        a.setVisible(Math.abs(n)<(horizontal?3:1.1f));
                        a.setPosition(Math.round((view.getWidth()-a.getWidth())/2+(horizontal?n*pitch:0)),
                            Math.round((view.getHeight()-a.getHeight())/2+(horizontal?0:n*pitch)));
                    }
                    return left==0;
                }
            });
        }
    }

    private com.badlogic.gdx.graphics.Texture details;
    private Image detail(int x,int y,int width,int height) {
        if(details==null) details=new com.badlogic.gdx.graphics.Texture(Gdx.files.classpath("raid/details.png"));
        return new Image(new TextureRegion(details,x,y,width,height));
    }

    @Override public void onRelease() {
        super.onRelease();
        if(pixel!=null){pixel.dispose();pixel=null;}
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
                    if(index<2)send(index==0?"spin":"spin10");
                    else closeOverlay();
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
            if(data.has("prize"))showBoard(data,"case");
        })));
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
        if(prizesBusy() && op.equals("spin")) return;
        busy=true;
        JSONObject a=new JSONObject().put("op",op).put("casino",true).put("ticket",ticket);
        BrainOutClient.SocialController.sendRequest("raid_terminal",a,new SocialController.RequestCallback(){
            public void success(JSONObject reply) {
                Gdx.app.postRunnable(() -> {
                    if (reply.has("outcomes")) showBoard(reply,op);
                    else if (reply.has("reels")) showSlotSpin(reply);
                    else if (reply.has("prize")) showBoard(reply,op);
                    else {
                        busy = false;
                        renderReply(reply);
                    }
                });
            }
            public void error(String reason){Gdx.app.postRunnable(()->{closeOverlay(); panel.clearChildren();if (op.equals("case") || op.equals("case10")) {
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
        panel.invalidateHierarchy();
        panel.validate();
    }
}