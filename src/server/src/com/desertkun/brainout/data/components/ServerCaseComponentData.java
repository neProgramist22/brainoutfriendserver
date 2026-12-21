package com.desertkun.brainout.data.components;

import com.badlogic.gdx.math.MathUtils;
import com.desertkun.brainout.data.gamecase.gen.StatCardData;
import com.badlogic.gdx.utils.Array;
import com.desertkun.brainout.BrainOut;
import com.desertkun.brainout.client.PlayerClient;
import com.desertkun.brainout.content.components.CardComponent;
import com.desertkun.brainout.content.components.ItemLimitsComponent;
import com.desertkun.brainout.content.components.ServerCardComponent;
import com.desertkun.brainout.content.components.ServerCaseComponent;
import com.desertkun.brainout.content.gamecase.CardGroup;
import com.desertkun.brainout.content.gamecase.Case;
import com.desertkun.brainout.content.gamecase.gen.Card;
import com.desertkun.brainout.data.components.base.Component;
import com.desertkun.brainout.data.gamecase.CaseData;
import com.desertkun.brainout.data.gamecase.gen.CardData;
import com.desertkun.brainout.events.Event;
import com.desertkun.brainout.online.UserProfile;
import com.desertkun.brainout.utils.WeightedRandom;

import com.desertkun.brainout.reflection.Reflect;
import com.desertkun.brainout.reflection.ReflectAlias;

@Reflect("ServerCaseComponent")
@ReflectAlias("data.components.ServerCaseComponentData")
public class ServerCaseComponentData extends Component<ServerCaseComponent>
{
    private final CaseData caseData;

    public ServerCaseComponentData(CaseData caseData,
                                   ServerCaseComponent caseComponent)
    {
        super(caseData, caseComponent);

        this.caseData = caseData;
    }


    public boolean resourceCards()
    {
        // Only reuse the original artwork. The wallet and stash are credited together.
        return addResourceCard("gen-ru-100000", "rub", 1000)
            && addResourceCard("gen-gears-2", "tokens", 5)
            && addResourceCard("gen-nuclear-50", "junk", 5);
    }

    private boolean addResourceCard(String id, String stat, int amount)
    {
        Card template = BrainOut.ContentMgr.get(id, Card.class);
        if (template == null) return false;
        CardData data = template.getCard(caseData, "default");
        if (!(data instanceof StatCardData)) return false;
        StatCardData value = (StatCardData)data;
        value.setStat(stat);
        value.setAmount(amount);
        caseData.getCards().add(new CaseData.CardResult(value, caseData));
        return true;
    }

    public void generate(PlayerClient playerClient, UserProfile profile)
    {
        Case gamecase = ((Case) caseData.getContent());

        String[] pool = gamecase.localSkins();
        if (pool != null)
        {
            if (pool.length == 0) return;
            String id = pool[MathUtils.random(pool.length - 1)];
            com.desertkun.brainout.content.OwnableContent skin =
                BrainOut.ContentMgr.get(id, com.desertkun.brainout.content.OwnableContent.class);
            if (skin == null) return;
            boolean duplicate = profile.hasItem(skin);
            // The template supplies card artwork only. The pool determines the actual reward.
            Card template = BrainOut.ContentMgr.get(duplicate ? "gen-gears-2" : "gen-skin-ak12-salad", Card.class);
            if (template == null) return;
            ServerCardComponent component = template.getComponentFrom(ServerCardComponent.class);
            if (component == null) return;
            CardData result = template.getCard(caseData, "default");
            if (duplicate)
            {
                component.generate(result);
                ((StatCardData)result).setAmount(MathUtils.random(1, 2));
            }
            else
            {
                com.desertkun.brainout.data.gamecase.gen.ContentCardData prize =
                    (com.desertkun.brainout.data.gamecase.gen.ContentCardData)result;
                prize.setCardContent(skin);
                prize.setAmount(1);
            }
            if (com.desertkun.brainout.content.instrument.InstrumentSkin.localMelee(skin))
            {
                com.desertkun.brainout.content.shop.InstrumentSlotItem weapon =
                    ((com.desertkun.brainout.content.instrument.InstrumentSkin)skin).getSlotItem();
                if (profile.itemsHave(weapon) == 0) profile.addItem(weapon, 1);
            }
            component.apply(playerClient, profile, result);
            if(!duplicate)playerClient.skills.skin(id);
            caseData.getCards().add(new CaseData.CardResult(result, caseData));
            return;
        }

        for (Case.Card card : gamecase.getCards())
        {
            Array<Card> generators = new Array<>();
            // select the applicable generators of the groups in this cardData
            for (CardGroup group : card.getGroups())
            {
                generators.addAll(BrainOut.ContentMgr.queryContentTpl(Card.class,
                    (content) ->
                    {
                        if (!content.getGroup().equals(group) || !Case.normalReward(content))
                        {
                            return false;
                        }

                        ItemLimitsComponent limits = content.getComponent(ItemLimitsComponent.class);

                        if (limits != null && !limits.getLimits().passes(profile))
                            return false;

                        CardComponent scc = content.getComponentFrom(CardComponent.class);

                        return scc != null && scc.applicable(profile);
                    }));
            }

            Card reward = generators.size > 0 ? WeightedRandom.random(Card.class, generators) : null;
            // A previous card can exhaust a one-time group during this same opening.
            boolean compensate = !BrainOut.OnlineEnabled() && (reward == null ||
                reward.getComponentFrom(ServerCardComponent.class) == null);
            if (compensate)
            {
                reward = BrainOut.ContentMgr.get("gen-gears-2", Card.class);
            }
            if (reward != null)
            {

                CardData result = reward.getCard(caseData, "default");
                ServerCardComponent scc = reward.getComponentFrom(ServerCardComponent.class);
                if (scc == null) continue;
                scc.generate(result);
                if (compensate && result instanceof StatCardData)
                {
                    ((StatCardData) result)
                        .setAmount(MathUtils.random(1, 2));
                }
                scc.apply(playerClient, profile, result);
                caseData.getCards().add(new CaseData.CardResult(result, caseData));
            }
        }
    }

    @Override
    public boolean hasRender()
    {
        return false;
    }

    @Override
    public boolean hasUpdate()
    {
        return false;
    }

    @Override
    public boolean onEvent(Event event)
    {
        return false;
    }
}
