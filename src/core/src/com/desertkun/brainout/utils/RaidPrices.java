package com.desertkun.brainout.utils;
import com.desertkun.brainout.utils.FriendSkills;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.desertkun.brainout.content.consumable.impl.DecayConsumableItem;
import com.desertkun.brainout.content.consumable.impl.InstrumentConsumableItem;
import java.io.InputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import com.desertkun.brainout.data.consumable.ConsumableRecord;
import com.desertkun.brainout.data.instrument.InstrumentData;

public final class RaidPrices {
    private static final java.util.Map<String, JsonValue> rules = load();

    private static java.util.Map<String, JsonValue> load() {
        java.util.Map<String, JsonValue> result = new java.util.HashMap<>();
        try (InputStream stream = RaidPrices.class.getResourceAsStream("/raid-prices.json")) {
            if (stream == null) throw new IllegalStateException("Missing raid-prices.json");
            for (JsonValue rule : new JsonReader().parse(stream)) result.put(rule.name, rule);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return result;
    }

    // Round once per sale line, including partially sold stacks.
    public static BigDecimal price(ConsumableRecord record, int count) {
        if(Traders.NOTE.equals(record.getItem().getContent().getID()))
            return BigDecimal.valueOf((Traders.valid(record.getItem())?500L:100L)*count);
        if (record.getItem() instanceof InstrumentConsumableItem) {
            InstrumentData gun = ((InstrumentConsumableItem)record.getItem()).getInstrumentData();
            if (gun != null && gun.getInfo().skin != null &&
                "skin-weapon-desert-gold".equals(gun.getInfo().skin.getID()))
                return BigDecimal.valueOf(2500L * count);
        }
        JsonValue rule = rules.get(record.getItem().getContent().getID());
        if (rule == null) return BigDecimal.valueOf(100L * count);
        if (!rule.getBoolean("sellable")) return BigDecimal.ZERO;
        BigDecimal value = new BigDecimal(rule.getString("basePrice"));
        String mode = rule.getString("qualityMode");
        if (!mode.equals("fixed") && record.hasQuality()) {
            int quality = Math.min(100, record.getQuality());
            if (quality == 0) return BigDecimal.ZERO;
            BigDecimal floor = new BigDecimal(rule.getString("minPrice"));
            BigDecimal ratio = BigDecimal.valueOf(quality, 2);
            if (mode.equals("square")) ratio = ratio.multiply(ratio);
            value = floor.add(value.subtract(floor).multiply(ratio));
        }
        int uses = 1, max = 1;
        if (rule.getBoolean("useRemaining") && record.getItem() instanceof DecayConsumableItem) {
            DecayConsumableItem item = (DecayConsumableItem) record.getItem();
            max = Math.max(1, item.getMax());
            uses = Math.max(0, Math.min(max, item.getUses()));
        }
        return value.multiply(BigDecimal.valueOf((long) count * uses))
            .divide(BigDecimal.valueOf(max), 2, RoundingMode.HALF_UP);
    }

    public static String display(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    public static boolean premium(ConsumableRecord record) {
        if (price(record, 1).compareTo(BigDecimal.valueOf(100)) > 0) return true;
        if (!(record.getItem() instanceof InstrumentConsumableItem)) return false;
        InstrumentData weapon = ((InstrumentConsumableItem)record.getItem()).getInstrumentData();
        return weapon != null && weapon.getInfo().skin != null &&
            "skin-weapon-desert-gold".equals(weapon.getInfo().skin.getID());
    }

    public static BigDecimal sale(com.desertkun.brainout.data.active.PlayerData p, ConsumableRecord r, int n) {
        BigDecimal base=price(r,n);
        if("freeplay-ru".equals(r.getItem().getContent().getID()))return base;
        int percent=100+(int)FriendSkills.bonus(p,6,5,10,15);
        return base.multiply(BigDecimal.valueOf(percent,2)).setScale(2,RoundingMode.HALF_UP);
    }

}
