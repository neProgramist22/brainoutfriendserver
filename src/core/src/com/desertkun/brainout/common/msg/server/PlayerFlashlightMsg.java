package com.desertkun.brainout.common.msg.server;

import com.desertkun.brainout.common.msg.UdpMessage;
import com.desertkun.brainout.data.active.PlayerData;

public class PlayerFlashlightMsg implements UdpMessage
{
    public int object;
    public int d;
    public boolean on;

    public PlayerFlashlightMsg() {}
    public PlayerFlashlightMsg(PlayerData playerData, boolean on)
    {
        this.object = playerData.getId();
        this.d = playerData.getDimensionId();
        this.on = on;
    }
}
