package com.penguinas.com.eventmanager.loot;

import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

public class LootItem {
    public int minAmount;
    public ItemStack item;
    public int chance;
    public int maxAmount;
    public boolean randomAmount;

    public LootItem() {}

    public LootItem(int minAmount, ItemStack item, int chance, int maxAmount, boolean randomAmount) {
        this.minAmount = minAmount;
        this.item = item;
        this.chance = chance;
        this.maxAmount = maxAmount;
        this.randomAmount = randomAmount;
    }

    public Map<String, Object> toMap(String itemBase64, String itemSNBT) {
        Map<String, Object> m = new HashMap<>();
        m.put("minAmount", minAmount);
        m.put("item_base64", itemBase64);
        m.put("item_snbt", itemSNBT);
        m.put("chance", chance);
        m.put("maxAmount", maxAmount);
        m.put("randomAmount", randomAmount ? 1 : 0);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static LootItem fromMap(Map<String, Object> m, org.bukkit.inventory.ItemStack itemStackParsed) {
        if (m == null) return null;
        LootItem li = new LootItem();
        Object o;
        o = m.get("minAmount");
        li.minAmount = (o instanceof Number) ? ((Number) o).intValue() : 1;
        li.item = itemStackParsed;
        o = m.get("chance");
        li.chance = (o instanceof Number) ? ((Number) o).intValue() : 0;
        o = m.get("maxAmount");
        li.maxAmount = (o instanceof Number) ? ((Number) o).intValue() : 64;
        o = m.get("randomAmount");
        if (o instanceof Number) li.randomAmount = ((Number) o).intValue() != 0;
        else if (o instanceof Boolean) li.randomAmount = (Boolean) o;
        else li.randomAmount = false;
        return li;
    }
}