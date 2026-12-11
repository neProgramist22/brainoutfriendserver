package com.desertkun.brainout.utils;

import com.desertkun.brainout.content.consumable.impl.InstrumentConsumableItem;
import com.desertkun.brainout.data.consumable.ConsumableRecord;
import com.desertkun.brainout.data.instrument.InstrumentData;

public final class RaidPrices {
    public static int price(ConsumableRecord record) { String id = record.getItem().getContent().getID();
        if ("instrument-ext-st".equals(id)) return 5000;
        return "freeplay-ru".equals(id) ? 1 : 100; }

    public static boolean premium(ConsumableRecord record) {
        if (price(record) > 100) return true;
        if (!(record.getItem() instanceof InstrumentConsumableItem)) return false;
        InstrumentData weapon = ((InstrumentConsumableItem)record.getItem()).getInstrumentData();
        return weapon != null && weapon.getInfo().skin != null &&
            "skin-weapon-desert-gold".equals(weapon.getInfo().skin.getID());
    }
}
