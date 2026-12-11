package com.desertkun.brainout.common.msg.client;

import com.desertkun.brainout.common.msg.UdpMessage;

public class ToggleFlashlightMsg implements UdpMessage
{
    public boolean on;

    public ToggleFlashlightMsg() {}
    public ToggleFlashlightMsg(boolean on)
    {
        this.on = on;
    }
}
