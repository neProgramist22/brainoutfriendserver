package com.desertkun.brainout.data.components;

import com.desertkun.brainout.content.components.HealthComponent;
import com.desertkun.brainout.data.components.base.ComponentObject;
import com.desertkun.brainout.reflection.Reflect;

// Mirror durability sent by the server. Only the server handles shield destruction.
@Reflect("InstrumentHealthComponent")
public class ClientInstrumentHealthData extends HealthComponentData<HealthComponent>
{
    public ClientInstrumentHealthData(ComponentObject owner)
    {
        super(owner, new HealthComponent());
    }
}
