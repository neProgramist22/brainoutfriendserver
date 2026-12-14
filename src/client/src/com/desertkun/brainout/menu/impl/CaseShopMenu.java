package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.content.OwnableContent;
import com.desertkun.brainout.content.components.ContentCardComponent;
import com.desertkun.brainout.content.components.IconComponent;
import com.desertkun.brainout.content.gamecase.CardGroup;
import com.desertkun.brainout.content.gamecase.Case;
import com.desertkun.brainout.content.gamecase.gen.Card;
import com.desertkun.brainout.menu.Menu;

import java.util.ArrayList;
import java.util.List;

public class CaseShopMenu extends Menu
{
    private final RaidTerminalMenu terminal;
    private final Array<Case> cases;
    private final ObjectMap<CardGroup, Array<Card>> cardsByGroup;
    private final ObjectMap<String, OwnableContent> contentByTitle;

    private Case selected;
    private Table listRows;
    private Table details;
    private ScrollPane detailsPane;
    private Label status;

    @Override
    public void pop()
    {
        if (terminal == null || !terminal.isBusy()) super.pop();
    }

    public CaseShopMenu(RaidTerminalMenu terminal)
    {
        this(terminal, null);
    }

    CaseShopMenu(RaidTerminalMenu terminal, Case preview)
    {
        this.terminal = terminal;

        cases = BrainOutClient.ContentMgr.queryContent(Case.class,
            c -> preview != null ? c == preview : !"case-secret".equals(c.getID()) && !"case-5year".equals(c.getID()));
        cases.sort((a, b) -> caseTitle(a).compareToIgnoreCase(caseTitle(b)));

        cardsByGroup = new ObjectMap<>();
        contentByTitle = new ObjectMap<>();

        for (OwnableContent content : BrainOutClient.ContentMgr.queryContentTpl(OwnableContent.class, c -> true))
        {
            if (content.getTitle() == null)
                continue;

            String title = content.getTitle().get();

            if (title != null && !title.isEmpty())
                contentByTitle.put(title, content);
        }

        Array<Card> cards = BrainOutClient.ContentMgr.queryContent(Card.class, c -> true);

        for (Card card : cards)
        {
            CardGroup group = card.getGroup();

            if (group == null)
                continue;

            Array<Card> list = cardsByGroup.get(group);

            if (list == null)
            {
                list = new Array<>();
                cardsByGroup.put(group, list);
            }

            list.add(card);
        }

        selected = cases.size > 0 ? cases.get(0) : null;
    }

    @Override
    protected TextureRegion getBackground()
    {
        return BrainOutClient.getRegion("bg-ingame");
    }

    public void setStatus(String text)
    {
        if (status != null)
            status.setText(text);
    }

    @Override
    public Table createUI()
    {
        Table window = new Table(BrainOutClient.Skin);
        window.pad(16);

        window.add(new Label(terminal == null ? "Возможные награды" : "Выбор контейнера", BrainOutClient.Skin, "title-medium"))
            .colspan(2).pad(8).row();

        listRows = new Table(BrainOutClient.Skin);
        listRows.top().left();

        ScrollPane listPane = new ScrollPane(listRows, BrainOutClient.Skin, "scroll-default");
        listPane.setScrollingDisabled(true, false);
        listPane.setFadeScrollBars(false);

        Table listBox = new Table(BrainOutClient.Skin);
        listBox.setBackground("form-gray");
        listBox.add(listPane).size(430, 560).pad(6);

        details = new Table(BrainOutClient.Skin);
        details.top().left();

        detailsPane = new ScrollPane(details, BrainOutClient.Skin, "scroll-default");
        detailsPane.setScrollingDisabled(true, false);
        detailsPane.setFadeScrollBars(false);

        Table detailsBox = new Table(BrainOutClient.Skin);
        detailsBox.setBackground("form-gray");
        detailsBox.add(detailsPane).size(600, 560).pad(6);

        window.add(listBox).top().padRight(12);
        window.add(detailsBox).top().row();

        Table bottom = new Table(BrainOutClient.Skin);
        status = new Label("", BrainOutClient.Skin, "title-small");
        status.setColor(1f, 0.55f, 0.35f, 1f);

        TextButton buy = new TextButton("Купить за 100 жетонов", BrainOutClient.Skin, "button-default");
        buy.addListener(new ChangeListener()
        {
            @Override
            public void changed(ChangeEvent event, Actor actor)
            {
                if (terminal != null && selected != null)
                {
                    terminal.buyCase(selected.getID(), CaseShopMenu.this);
                }
            }
        });

        TextButton back = new TextButton("Назад", BrainOutClient.Skin, "button-default");
        back.addListener(new ChangeListener()
        {
            @Override
            public void changed(ChangeEvent event, Actor actor)
            {
                pop();
            }
        });

        bottom.add(status).expandX().left().padRight(8);
        if (terminal != null) bottom.add(buy).height(40).width(260);
        bottom.add(back).height(40).width(120).padLeft(8);

        window.add(bottom).colspan(2).fillX().padTop(10).row();

        refreshList();
        renderDetails();

        return window;
    }

    private String caseTitle(Case content)
    {
        String title = content.displayName();

        if (title == null || title.isEmpty() ||
            title.equals(content.getID()) || title.startsWith("CASE_"))
        {
            String id = content.getID();

            if (id.startsWith("case-"))
                id = id.substring("case-".length());

            return id.replace('-', ' ').toUpperCase();
        }

        return title;
    }

    private String cardsLeft(int count)
    {
        int mod10 = count % 10;
        int mod100 = count % 100;

        if (mod10 == 1 && mod100 != 11)
            return count + " карточка";

        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 10 || mod100 >= 20))
            return count + " карточки";

        return count + " карточек";
    }

    private void refreshList()
    {
        listRows.clearChildren();

        for (final Case content : cases)
        {
            Table row = new Table(BrainOutClient.Skin);
            row.setBackground(content == selected ? "form-border-red" : "form-gray");
            row.pad(4);

            IconComponent icon = content.getComponent(IconComponent.class);

            if (icon != null && icon.getIcon() != null)
            {
                row.add(new Image(icon.getIcon())).size(64, 28).padRight(8);
            }

            Label title = new Label(caseTitle(content), BrainOutClient.Skin, "title-small");
            title.setEllipsis(true);
            row.add(title).left().expandX();

            row.addListener(new ClickListener()
            {
                @Override
                public void clicked(InputEvent event, float x, float y)
                {
                    Menu.playSound(MenuSound.select);
                    selected = content;
                    refreshList();
                    renderDetails();
                    detailsPane.setScrollY(0);
                    detailsPane.updateVisualScroll();
                }
            });

            listRows.add(row).fillX().padBottom(2).row();
        }
    }

    private String rewardTitle(Card card)
    {
        ContentCardComponent component = card.getComponent(ContentCardComponent.class);

        if (component != null)
        {
            OwnableContent content = component.getOwnableContent();

            if (content != null)
            {
                return content.getTitle().get();
            }
        }

        String title = card.getTitle().get();

        return title == null || title.isEmpty() ? card.getID() : title;
    }

    private void renderDetails()
    {
        details.clearChildren();

        if (selected == null)
        {
            details.add(new Label("Нет доступных контейнеров", BrainOutClient.Skin, "title-small")).pad(12);
            return;
        }

        IconComponent icon = selected.getComponent(IconComponent.class);

        if (icon != null && icon.getIcon() != null)
        {
            details.add(new Image(icon.getIcon())).size(240, 96).padBottom(8).row();
        }

        Label title = new Label(caseTitle(selected), BrainOutClient.Skin, "title-medium");
        details.add(title).left().row();

        if (selected.localResources())
        {
            details.add(new Label("1 000 руб.    •    5 жетонов    •    5 ед. хлама на склад",
                BrainOutClient.Skin, "title-small")).left().padTop(10).row();
            details.add(new Label("На складе потребуется 0,5 кг свободного места.",
                BrainOutClient.Skin, "title-small")).left().row();
            return;
        }

        String[] pool = selected.localSkins();
        if (pool != null)
        {
            String odds = String.format(java.util.Locale.forLanguageTag("ru"), "%.2f%%", 100.0 / pool.length);
            details.add(new Label("Один скин из " + pool.length + "  /  по " + odds + "  /  дубль: 1 или 2 жетона",
                BrainOutClient.Skin, "title-yellow")).left().padBottom(8).row();
            for (String id : pool)
            {
                com.desertkun.brainout.content.OwnableContent item =
                    BrainOutClient.ContentMgr.get(id, com.desertkun.brainout.content.OwnableContent.class);
                if (item == null) continue;
                Table row = new Table();
                row.add(RaidTerminalMenu.preview(item)).size(110, 64);
                Label label = new Label(item.getTitle().get(), BrainOutClient.Skin, "title-small");
                label.setWrap(true);
                row.add(label).width(300).left();
                if (BrainOutClient.ClientController.getUserProfile().hasItem(item))
                    row.add(new Label("В коллекции", BrainOutClient.Skin, "title-small")).left();
                details.add(row).left().row();
            }
            return;
        }

        if (selected.getDescription() != null && selected.getDescription().isValid())
        {
            Label description = new Label(selected.getDescription().get(), BrainOutClient.Skin, "title-small");
            description.setWrap(true);
            details.add(description).width(560).left().padBottom(10).row();
        }

        details.add(new Label("Содержимое", BrainOutClient.Skin, "title-yellow")).left().padTop(4).row();

        for (int index = 0; index < selected.getCards().size; index++)
        {
            Case.Card slot = selected.getCards().get(index);

            List<Card> cards = new ArrayList<>();
            float total = 0;

            for (CardGroup group : slot.getGroups())
            {
                Array<Card> groupCards = cardsByGroup.get(group);

                if (groupCards == null)
                    continue;

                for (Card card : groupCards)
                {
                    if (Case.normalReward(card) && !cards.contains(card))
                    {
                        cards.add(card);
                        total += Math.max(0, card.getWeight());
                    }
                }
            }

            cards.sort((a, b) -> Float.compare(b.getWeight(), a.getWeight()));

            Table slotTable = new Table(BrainOutClient.Skin);
            slotTable.add(new Label("Слот " + (index + 1), BrainOutClient.Skin, "title-small"))
                .left().expandX().row();

            if (cards.isEmpty())
                slotTable.add(new Label("Компенсация 1–2 жетона", BrainOutClient.Skin, "title-small")).left().row();
            int shown = 0;

            for (Card card : cards)
            {
                if (terminal != null && shown >= 6)
                    break;

                float chance = total > 0 ? Math.max(0, card.getWeight()) * 100f / total : 0;

                Table line = new Table(BrainOutClient.Skin);
                Label name = new Label(rewardTitle(card), BrainOutClient.Skin, "title-small");
                name.setEllipsis(true);
                line.add(name).left().expandX();
                if (terminal != null) line.add(new Label(String.format("%.2f%%", chance), BrainOutClient.Skin, "title-small"))
                    .right().padLeft(8);
                slotTable.add(line).fillX().padLeft(8).row();

                ContentCardComponent cardComponent = card.getComponent(ContentCardComponent.class);
                OwnableContent reward = cardComponent != null ? cardComponent.getOwnableContent() : null;

                if (reward == null && card instanceof com.desertkun.brainout.content.gamecase.gen.ContentCard)
                {
                    reward = ((com.desertkun.brainout.content.gamecase.gen.ContentCard) card).getContent();
                }

                if (reward == null)
                {
                    reward = contentByTitle.get(rewardTitle(card));
                }

                boolean skin = reward instanceof com.desertkun.brainout.content.instrument.InstrumentSkin
                    || reward instanceof com.desertkun.brainout.content.shop.PlayerSkinSlotItem;

                if (skin)
                {
                    Table rewardIcon = RaidTerminalMenu.preview(reward);
                    if (rewardIcon.getChildren().size > 0)
                    {
                        rewardIcon.setClip(true);
                        slotTable.add(rewardIcon).size(110, 44).left().padLeft(8).row();
                    }
                }

                shown++;
            }

            if (cards.size() > shown)
            {
                slotTable.add(new Label("… ещё " + cardsLeft(cards.size() - shown),
                    BrainOutClient.Skin, "title-small")).left().padLeft(8).row();
            }

            details.add(slotTable).fillX().padBottom(6).row();
        }
    }
}
