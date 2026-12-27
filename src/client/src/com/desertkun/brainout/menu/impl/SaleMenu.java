package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.client.SocialController;
import com.desertkun.brainout.components.PlayerOwnerComponent;
import com.desertkun.brainout.content.components.IconComponent;
import com.desertkun.brainout.content.consumable.ConsumableItem;
import com.desertkun.brainout.content.consumable.impl.InstrumentConsumableItem;
import com.desertkun.brainout.content.instrument.Instrument;
import com.desertkun.brainout.data.active.PlayerData;
import com.desertkun.brainout.data.consumable.ConsumableContainer;
import com.desertkun.brainout.data.consumable.ConsumableRecord;
import com.desertkun.brainout.menu.Menu;
import com.desertkun.brainout.menu.ui.BorderActor;
import com.desertkun.brainout.menu.ui.ConsumableInventoryPanel;
import com.desertkun.brainout.menu.ui.InventoryPanel;
import com.desertkun.brainout.utils.ContentImage;
import com.desertkun.brainout.utils.RaidPrices;
import java.math.BigDecimal;
import org.json.JSONArray;
import org.json.JSONObject;

public class SaleMenu extends Menu
{
    private final PlayerData playerData;
    private final PlayerOwnerComponent owner;
    private final ConsumableContainer inventory;
    private final ConsumableContainer cart;

    private SalePanel sourcePanel;
    private SalePanel cartPanel;
    private Table equippedRows;
    private TextButton sellButton;
    private Label status;
    private Label weightLabel;
    private ProgressBar weightBar;

    private String ticket = "";
    private boolean sold;
    private boolean busy;

    public SaleMenu(PlayerData playerData)
    {
        this.playerData = playerData;

        PlayerOwnerComponent poc = playerData.getComponent(PlayerOwnerComponent.class);
        this.owner = poc;
        this.inventory = poc != null ? poc.getConsumableContainer() : null;
        this.cart = new ConsumableContainer(playerData);
    }

    @Override
    public Table createUI()
    {
        Table window = new Table(BrainOutClient.Skin);
        window.pad(10);

        window.add(new Label("ПРОДАЖА", BrainOutClient.Skin, "title-medium")).colspan(2).pad(6).row();

        Table left = new Table(BrainOutClient.Skin);
        left.align(Align.top);

        Label cartTitle = new Label("К ПРОДАЖЕ", BrainOutClient.Skin, "title-small");
        cartTitle.setAlignment(Align.center);
        left.add(new BorderActor(cartTitle, 192, "button-tab-checked")).fillX().row();

        cartPanel = new SalePanel(cart, true);
        left.add(cartPanel).size(228, 400).row();

        sellButton = new TextButton("Подтвердить продажу", BrainOutClient.Skin, "button-checkable-green");
        sellButton.setProgrammaticChangeEvents(false);
        sellButton.setDisabled(true);
        sellButton.addListener(new ChangeListener()
        {
            @Override
            public void changed(ChangeEvent event, Actor actor)
            {
                sell();
            }
        });
        left.add(sellButton).fillX().height(56).padTop(8).row();

        Table right = new Table(BrainOutClient.Skin);
        right.align(Align.top);

        Label inventoryTitle = new Label("ИНВЕНТАРЬ", BrainOutClient.Skin, "title-yellow");
        inventoryTitle.setAlignment(Align.center);
        right.add(new BorderActor(inventoryTitle, 192)).fillX().row();

        sourcePanel = new SalePanel(inventory, false);
        right.add(sourcePanel).size(428, 390).row();

        Table weightRoot = new Table(BrainOutClient.Skin);
        weightRoot.setBackground("form-gray");
        weightLabel = new Label("", BrainOutClient.Skin, "title-small");
        weightRoot.add(new Label("ОБЩИЙ ВЕС:", BrainOutClient.Skin, "title-yellow")).padLeft(8).expandX().left();
        weightRoot.add(weightLabel).pad(4).right().row();
        right.add(weightRoot).expandX().fillX().row();

        weightBar = new ProgressBar(0, Math.max(1, playerData.getMaxOverweight()), 0.05f, false,
            BrainOutClient.Skin, "progress-inventory");
        right.add(weightBar).expandX().fillX().padTop(-2).row();

        Table equipped = new Table(BrainOutClient.Skin);
        equipped.align(Align.top);

        Label equippedTitle = new Label("НАДЕТО", BrainOutClient.Skin, "title-small");
        equippedTitle.setAlignment(Align.center);
        equipped.add(new BorderActor(equippedTitle, 192)).fillX().row();

        equippedRows = new Table(BrainOutClient.Skin);
        equippedRows.top().left();

        ScrollPane equippedPane = new ScrollPane(equippedRows, BrainOutClient.Skin, "scroll-default");
        equippedPane.setScrollingDisabled(true, false);
        equippedPane.setFadeScrollBars(false);
        equipped.add(equippedPane).size(420, 400).row();

        window.add(left).top().pad(8);
        window.add(equipped).top().pad(8);
        window.add(right).top().pad(8).row();

        Table bottom = new Table(BrainOutClient.Skin);
        status = new Label("", BrainOutClient.Skin, "title-small");
        status.setColor(1f, 0.55f, 0.35f, 1f);

        TextButton close = new TextButton("Закрыть", BrainOutClient.Skin, "button-default");
        close.addListener(new ChangeListener()
        {
            @Override
            public void changed(ChangeEvent event, Actor actor)
            {
                pop();
            }
        });

        bottom.add(status).expandX().left();

        bottom.add(close).width(170).height(42);
        window.add(bottom).colspan(3).fillX().padTop(8).row();

        sourcePanel.init();
        cartPanel.init();

        updateWeight();
        updateTotal();
        refreshEquipped();
        loadTicket();

        return window;
    }

    @Override
    protected TextureRegion getBackground()
    {
        return null;
    }

    private void loadTicket()
    {
        JSONObject args = new JSONObject().put("op", "list").put("casino", false);

        BrainOutClient.SocialController.sendRequest("raid_terminal", args, new SocialController.RequestCallback()
        {
            @Override
            public void success(JSONObject reply)
            {
                Gdx.app.postRunnable(() ->
                {
                    ticket = reply.optString("ticket", "");
                    status.setText("");
                });
            }

            @Override
            public void error(String reason)
            {
                Gdx.app.postRunnable(() -> status.setText(reason));
            }
        });
    }

    private void updateWeight()
    {
        if (inventory == null)
            return;

        inventory.updateWeight();
        float weight = inventory.getWeight();
        float max = Math.max(1, playerData.getMaxOverweight());

        weightBar.setRange(0, max);
        weightBar.setValue(weight);
        weightLabel.setText((int) weight + " / " + (int) max + " кг");
    }

    private BigDecimal cartTotal()
    {
        BigDecimal total = BigDecimal.ZERO;

        for (ConsumableRecord record : cart.getData().values())
        {
            total = total.add(RaidPrices.sale(playerData, record, record.getAmount()));
        }

        return total;
    }

    private void updateTotal()
    {
        BigDecimal total = cartTotal();
        sellButton.setDisabled(cart.getData().size == 0);
        sellButton.setText(total.signum() > 0 ? "Продать за " + RaidPrices.display(total) + " руб." : "Подтвердить продажу");
    }

    private void refreshEquipped()
    {
        if (equippedRows == null)
            return;

        equippedRows.clearChildren();

        java.util.HashSet<Integer> seen = new java.util.HashSet<>();

        if (owner != null)
        {
            addEquipped(owner.getCurrentInstrumentRecord(), seen);
            addEquipped(owner.getHookedInstrumentRecord(), seen);
        }

        if (inventory != null)
        {
            for (ConsumableRecord record : inventory.getData().values())
                if (isEquipped(record)) addEquipped(record, seen);
        }

        if (equippedRows.getChildren().size == 0)
        {
            equippedRows.add(new Label("Ничего не надето", BrainOutClient.Skin, "title-small"))
                .pad(10).row();
        }
    }

    private void addEquipped(final ConsumableRecord record, java.util.Set<Integer> seen)
    {
        if (record == null || inventory == null || inventory.get(record.getId()) == null)
            return;

        if (!seen.add(record.getId()))
            return;

        Table row = new Table(BrainOutClient.Skin);
        row.setBackground("form-gray");
        row.pad(3);

        ConsumableItem item = record.getItem();
        Table art = new Table();

        if (item instanceof InstrumentConsumableItem)
        {
            InstrumentConsumableItem ic = (InstrumentConsumableItem) item;
            com.desertkun.brainout.content.Content icContent = ic.getContent();
            com.desertkun.brainout.content.Skin icSkin = ic.getInstrumentData().getInfo().skin;

            if (icContent != null && icContent.hasComponent(IconComponent.class))
            {
                ContentImage.RenderImage(icContent, art, 1);
            }
            else if (icSkin != null && icSkin.hasComponent(IconComponent.class) &&
                icSkin.getComponent(IconComponent.class).hasIcon("big-icon"))
            {
                ContentImage.RenderImage(icSkin, art, 1);
            }
            else
            {
                ContentImage.RenderInstrument(art, ic.getInstrumentData().getInfo());
            }
        }
        else
        {
            ContentImage.RenderImage(item.getContent(), art, 1);
        }

        IconComponent thumbnail=item.getContent().getComponent(IconComponent.class);
        if (thumbnail!=null && thumbnail.getIcon()!=null) {
            art.clearChildren();
            com.badlogic.gdx.scenes.scene2d.ui.Image image=new com.badlogic.gdx.scenes.scene2d.ui.Image(thumbnail.getIcon());
            image.setScaling(com.badlogic.gdx.utils.Scaling.fit);
            art.add(image).size(60,30);
        }
        row.add(art).size(64, 32).padRight(6);

        com.desertkun.brainout.content.Content content = item.getContent();

        String title = content != null ? content.getTitle().get() : String.valueOf(record.getId());
        if (title.codePointCount(0, title.length()) > 15)
            title = title.substring(0, title.offsetByCodePoints(0, 12)) + "...";
        Label name = new Label(title,
            BrainOutClient.Skin, "title-small");
        name.setEllipsis(true);
        row.add(name).minWidth(0).expandX().fillX().left();

        BigDecimal price = RaidPrices.sale(playerData, record, record.getAmount());
        Label priceLabel = new Label(RaidPrices.display(price) + " руб.", BrainOutClient.Skin, "title-small");
        priceLabel.setAlignment(Align.right);
        row.add(priceLabel).minWidth(priceLabel.getPrefWidth()).right().padLeft(4).padRight(2);

        if (isMelee(record))
        {
            Label notSold = new Label("НЕ ПРОДАЁТСЯ", BrainOutClient.Skin, "title-small");
            notSold.setAlignment(Align.center);
            notSold.setFontScale(0.8f);
            notSold.setEllipsis(true);
            notSold.setColor(0.65f, 0.65f, 0.65f, 1f);
            row.add(notSold).width(120).padLeft(8);
        }
        else
        {
            TextButton sell = new TextButton("Продать", BrainOutClient.Skin, "button-default");
            sell.addListener(new ChangeListener()
            {
                @Override
                public void changed(ChangeEvent event, Actor actor)
                {
                    toCart(record, record.getAmount());
                }
            });
            row.add(sell).width(120).height(34).padLeft(8);
        }

        equippedRows.add(row).width(392).padBottom(3).row();
    }

    private void refreshPanels()
    {
        sourcePanel.refresh();
        cartPanel.refresh();
        updateTotal();
        updateWeight();
        refreshEquipped();
    }

    private static void transfer(ConsumableContainer from, ConsumableContainer to,
                                 ConsumableRecord record, int amount)
    {
        if (record == null || from.get(record.getId()) != record || amount <= 0)
            return;

        int take = Math.min(amount, record.getAmount());
        ConsumableRecord existing = to.get(record.getId());
        // A split stack keeps its server ID on both sides of the sale.
        if (existing != null && existing.getItem() != record.getItem())
            return;

        ConsumableRecord moved = record;
        if (take == record.getAmount())
        {
            from.removeRecord(record, false);
        }
        else
        {
            from.decConsumable(record, take);
            if (existing == null)
            {
                moved = new ConsumableRecord(record.getItem(), take, record.getId());
                moved.setQuality(record.getQuality());
                moved.setTag(record.getTag());
                moved.setWho(record.getWho());
            }
        }

        if (existing == null)
            to.addRecord(moved);
        else
            existing.setAmount(existing.getAmount() + take);

        from.updateWeight();
        to.updateWeight();
    }

    private void toCart(ConsumableRecord record, int amount)
    {
        if (busy || inventory == null) return;
        transfer(inventory, cart, record, amount);
        refreshPanels();
    }

    private void toInventory(ConsumableRecord record, int amount)
    {
        if (busy || inventory == null) return;
        transfer(cart, inventory, record, amount);
        refreshPanels();
    }

    private void sell()
    {
        if (busy || cart.getData().size == 0)
            return;

        if (ticket == null || ticket.isEmpty())
        {
            status.setText("Обновите список.");
            return;
        }

        JSONArray items = new JSONArray();

        for (ConsumableRecord record : cart.getData().values())
        {
            items.put(new JSONObject()
                .put("record", record.getId())
                .put("content", record.getItem().getContent().getID())
                .put("amount", record.getAmount()));
        }

        JSONObject args = new JSONObject()
            .put("op", "checkout")
            .put("casino", false)
            .put("ticket", ticket)
            .put("items", items);

        busy = true;
        status.setText("");

        BrainOutClient.SocialController.sendRequest("raid_terminal", args, new SocialController.RequestCallback()
        {
            @Override
            public void success(JSONObject reply)
            {
                Gdx.app.postRunnable(() ->
                {
                    busy = false;
                    sold = true;
                    playSound(MenuSound.itemSold);
                    pop();
                });
            }

            @Override
            public void error(String reason)
            {
                Gdx.app.postRunnable(() ->
                {
                    busy = false;
                    status.setText(reason);
                });
            }
        });
    }

    private void restoreCart()
    {
        if (inventory == null || cart.getData().size == 0)
            return;

        Array<ConsumableRecord> records = new Array<>();

        for (ConsumableRecord record : cart.getData().values())
        {
            records.add(record);
        }

        for (ConsumableRecord record : records)
        {
            transfer(cart, inventory, record, record.getAmount());
        }

        inventory.updateWeight();
    }

    @Override
    public void pop()
    {
        if (busy) return;
        if (!sold)
        {
            restoreCart();
        }

        super.pop();
    }

    @Override
    public boolean keyDown(int keyCode)
    {
        if (keyCode == BrainOutClient.ClientSett.getControls().getKeyCode(
            com.desertkun.brainout.client.settings.KeyProperties.Keys.activate, com.badlogic.gdx.Input.Keys.E))
            return true;
        return super.keyDown(keyCode);
    }

    @Override
    public boolean escape()
    {
        pop();
        return true;
    }

    private boolean isMelee(ConsumableRecord record)
    {
        if (record == null)
            return false;

        ConsumableItem item = record.getItem();

        if (!(item instanceof InstrumentConsumableItem))
            return false;

        Instrument instrument = ((InstrumentConsumableItem) item).getInstrumentData().getInstrument();

        return instrument != null && instrument.getSlot() != null &&
            "slot-melee".equals(instrument.getSlot().getID());
    }

    private boolean isEquipped(ConsumableRecord record)
    {
        if (record.deviceEquipped) return true;
        if (owner != null && (record == owner.getCurrentInstrumentRecord() ||
            record == owner.getHookedInstrumentRecord()))
            return true;

        if (inventory != null)
        {
            com.desertkun.brainout.content.Content content = record.getItem().getContent();
            if ("instrument-ext-st".equals(content.getID())) return true;
            if (content instanceof com.desertkun.brainout.content.instrument.Instrument) {
                com.desertkun.brainout.content.instrument.Instrument weapon=(com.desertkun.brainout.content.instrument.Instrument)content;
                if (weapon.getSlot()!=null && ("slot-primary".equals(weapon.getSlot().getID()) ||
                    "slot-secondary".equals(weapon.getSlot().getID()))) return true;
            }
            for (String category : new String[]{"armor","jacket"}) {
                com.badlogic.gdx.utils.ObjectMap<Integer,ConsumableRecord> group=inventory.getCategory(category);
                if (group!=null && group.containsKey(record.getId())) return true;
            }
        }

        return false;
    }

    private class SalePanel extends ConsumableInventoryPanel
    {
        private final boolean saleSide;

        public SalePanel(ConsumableContainer inventory, boolean saleSide)
        {
            super(createDragAndDrop(), inventory, record -> saleSide || (!isEquipped(record) && !isMelee(record)));
            this.saleSide = saleSide;
        }

        @Override
        protected boolean includeMelee()
        {
            return true;
        }

        @Override
        protected String getItemButtonStyle()
        {
            return "button-inventory";
        }

        @Override
        protected InventoryItem newInventoryItem(InventoryRecord record, DragAndDropInventory inventory)
        {
            InventoryItem item = super.newInventoryItem(record, inventory);

            BigDecimal price = RaidPrices.sale(playerData, record.getRecord(), record.getRecord().getAmount());

            if (price.signum() > 0)
            {
                com.badlogic.gdx.scenes.scene2d.ui.Container<Label> label =
                    new com.badlogic.gdx.scenes.scene2d.ui.Container<>(
                        new Label(RaidPrices.display(price) + " руб.", BrainOutClient.Skin, "title-small"));
                label.setFillParent(true);
                label.top().right().pad(2);
                label.setTouchable(com.badlogic.gdx.scenes.scene2d.Touchable.disabled);
                item.getHolder().addActor(label);
            }

            return item;
        }

        @Override
        protected boolean clicked(InventoryRecord record, boolean primary)
        {
            if (!primary || record == null)
                return super.clicked(record, primary);

            if (Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT))
            {
                int amount = record.getRecord().getAmount();

                if (amount > 1)
                {
                    pushMenu(new AmountMenu(Math.max(amount / 2, 1), amount)
                    {
                        @Override
                        public void approve(int value)
                        {
                            if (saleSide) toInventory(record.getRecord(), value);
                            else toCart(record.getRecord(), value);
                        }

                        @Override
                        public void cancel()
                        {
                        }
                    });

                    return true;
                }
            }

            if (saleSide)
                toInventory(record.getRecord(), record.getRecord().getAmount());
            else
                toCart(record.getRecord(), record.getRecord().getAmount());

            return true;
        }
    }

    private InventoryPanel.InventoryDragAndDrop createDragAndDrop()
    {
        return new InventoryPanel.InventoryDragAndDrop()
        {
            @Override
            public void exchange(InventoryPanel.InventoryRecord record,
                                 InventoryPanel from, InventoryPanel to)
            {
                if (from == sourcePanel && to == cartPanel)
                {
                    toCart(record.getRecord(), record.getRecord().getAmount());
                }
                else if (from == cartPanel && to == sourcePanel)
                {
                    toInventory(record.getRecord(), record.getRecord().getAmount());
                }
            }
        };
    }
}
