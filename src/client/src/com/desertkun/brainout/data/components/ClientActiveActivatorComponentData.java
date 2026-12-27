package com.desertkun.brainout.data.components;

import com.desertkun.brainout.BrainOutClient;
import com.desertkun.brainout.common.msg.client.ActivateActiveMsg;
import com.desertkun.brainout.content.components.ClientActivatorConditionComponent;
import com.desertkun.brainout.content.components.ClientActiveActivatorComponent;
import com.desertkun.brainout.data.active.ActiveData;
import com.desertkun.brainout.data.active.PlayerData;
import com.desertkun.brainout.data.components.base.Component;
import com.desertkun.brainout.events.Event;
import com.desertkun.brainout.reflection.Reflect;
import com.desertkun.brainout.reflection.ReflectAlias;

@Reflect("ClientActiveActivatorComponent")
@ReflectAlias("data.components.ClientActiveActivatorComponentData")
public class ClientActiveActivatorComponentData<T extends ClientActiveActivatorComponent> extends Component<T>
{
    private final ActiveData activeData;

    public ClientActiveActivatorComponentData(ActiveData activeData,
                                              T activatorComponent)
    {
        super(activeData, activatorComponent);

        this.activeData = activeData;
    }

    public ActiveData getActiveData()
    {
        return activeData;
    }

    @Override
    public boolean onEvent(Event event)
    {
        return false;
    }

    public boolean activate(PlayerData playerData)
    {
        if (!test(playerData))
            return false;

        BrainOutClient.ClientController.sendTCP(new ActivateActiveMsg(activeData.getId(), ""));

        return true;
    }

    private boolean towerCache()
    {
        return activeData instanceof com.desertkun.brainout.data.active.PortalData &&
            ((com.desertkun.brainout.data.active.PortalData)activeData).isTowerCacheEntrance();
    }

    public boolean test(PlayerData currentPlayerData)
    {
        if (towerCache())
        {
            com.desertkun.brainout.components.PlayerOwnerComponent owner = currentPlayerData == null ? null :
                currentPlayerData.getComponent(com.desertkun.brainout.components.PlayerOwnerComponent.class);
            return owner != null && owner.getConsumableContainer().hasConsumable(
                ((com.desertkun.brainout.data.active.PortalData)activeData).getKey());
        }
        ClientActivatorConditionComponent condition =
                getComponentObject().getContent().getComponentFrom(ClientActivatorConditionComponent.class);

        return condition == null || condition.testCondition(currentPlayerData, getComponentObject());
    }

    public boolean dirty()
    {
        return false;
    }

    public String getFailedConditionLocalizedText()
    {
        if (towerCache()) return "Нужен ключ от тайника под вышкой";
        ClientActivatorConditionComponent condition =
                getComponentObject().getContent().getComponentFrom(ClientActivatorConditionComponent.class);

        if (condition == null)
        {
            return "";
        }

        return condition.getFailedConditionLocalizedText();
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

    public String getActivateText()
    {
        if (towerCache()) return "Тайник под вышкой";
        return getContentComponent().getActivateText().get();
    }
}
