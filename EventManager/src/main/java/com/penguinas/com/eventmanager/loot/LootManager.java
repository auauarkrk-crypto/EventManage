package com.penguinas.com.eventmanager.loot;

import com.penguinas.com.eventmanager.EventManager;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ConcurrentHashMap;

public class LootManager {
    private final EventManager plugin;
    private final File lootFolder;
    private final Map<String, List<LootItem>> cache = new ConcurrentHashMap<>();

    public LootManager(EventManager plugin) {
        this.plugin = plugin;
        this.lootFolder = new File(plugin.getDataFolder(), "loot");
        if (!lootFolder.exists()) lootFolder.mkdirs();
    }

    public List<LootItem> getLootFor(String eventName) {
        if (eventName == null) return new ArrayList<>();
        List<LootItem> cached = cache.get(eventName);
        if (cached != null) return new ArrayList<>(cached);
        List<LootItem> loaded = loadLootFor(eventName);
        cache.put(eventName, new ArrayList<>(loaded));
        return new ArrayList<>(loaded);
    }

    public List<LootItem> loadLootFor(String eventName) {
        try {
            if (eventName == null) return new ArrayList<>();
            File f = new File(lootFolder, eventName + "_loot.yml");
            if (!f.exists()) return new ArrayList<>();
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
            List<?> items = cfg.getList("items");
            if (items == null) return new ArrayList<>();
            List<LootItem> result = new ArrayList<>();
            for (Object o : items) {
                if (!(o instanceof Map)) continue;
                @SuppressWarnings("unchecked")
                Map<String, Object> m = (Map<String, Object>) o;
                String base64 = null;
                String snbt = null;
                Object itemObj = m.get("item_base64");
                if (itemObj instanceof String) base64 = (String) itemObj;
                Object snbtObj = m.get("item_snbt");
                if (snbtObj instanceof String) snbt = (String) snbtObj;
                ItemStack is = null;
                try {
                    if (base64 != null && !base64.isEmpty()) is = ItemSerializer.fromBase64(base64);
                } catch (Throwable ignored) {}
                if (is == null) {
                    try {
                        if (snbt != null && !snbt.isEmpty()) is = SNBTItemSerializer.fromSNBT(snbt);
                    } catch (Throwable ignored) {}
                }
                LootItem li = LootItem.fromMap(m, is);
                if (li != null) result.add(li);
            }
            cache.put(eventName, new ArrayList<>(result));
            return result;
        } catch (Throwable t) {
            plugin.getLogger().warning("Ошибка чтения лута для ивента: " + t.getMessage());
            return new ArrayList<>();
        }
    }

    public boolean saveLootFor(String eventName, List<LootItem> list) {
        try {
            if (eventName == null) return false;
            if (!lootFolder.exists()) {
                if (!lootFolder.mkdirs()) {
                    // keep warning only on failure to create folder
                    plugin.getLogger().warning("Не удалось создать папку лута: " + lootFolder.getAbsolutePath());
                }
            }
            File f = new File(lootFolder, eventName + "_loot.yml");
            YamlConfiguration cfg = new YamlConfiguration();
            List<Object> items = new ArrayList<>();
            if (list != null) {
                for (LootItem li : list) {
                    String base64 = "";
                    String snbt = "";
                    try {
                        if (li != null && li.item != null) base64 = ItemSerializer.toBase64(li.item);
                    } catch (Throwable ex) {
                        plugin.getLogger().fine("Item -> base64 serialization failed: " + ex.getMessage());
                    }
                    try {
                        if (li != null && li.item != null) snbt = SNBTItemSerializer.toSNBT(li.item);
                    } catch (Throwable ex) {
                        plugin.getLogger().fine("Item -> SNBT serialization failed: " + ex.getMessage());
                    }
                    try {
                        items.add(li.toMap(base64, snbt));
                    } catch (Throwable ex) {
                        plugin.getLogger().fine("Failed to convert LootItem to map for saving: " + ex.getMessage());
                    }
                }
            }
            cfg.set("items", items);
            try {
                cfg.save(f);
            } catch (Exception e) {
                plugin.getLogger().warning("Ошибка при сохранении файла лута " + f.getAbsolutePath() + ": " + e.getMessage());
                return false;
            }
            cache.put(eventName, new ArrayList<>(list == null ? new ArrayList<>() : list));
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("Ошибка сохранения лута для ивента: " + t.getMessage());
            return false;
        }
    }

    public void fillInventoryFromLootList(org.bukkit.inventory.Inventory inv, List<LootItem> list) {
        if (inv == null) return;
        inv.clear();
        if (list == null || list.isEmpty()) return;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        List<ItemStack> pool = new ArrayList<>();
        for (LootItem li : list) {
            if (li == null || li.item == null) continue;
            int chance = Math.max(0, li.chance);
            int roll = rnd.nextInt(100) + 1;
            if (chance < 100 && roll > chance) continue;
            int amount = Math.max(1, li.minAmount);
            if (li.randomAmount) {
                int max = Math.max(amount, li.maxAmount);
                amount = amount + rnd.nextInt(Math.max(1, max - amount + 1));
            } else {
                amount = Math.min(li.maxAmount, amount);
            }
            org.bukkit.inventory.ItemStack is = li.item.clone();
            int stackMax = Math.max(1, is.getMaxStackSize());
            int toSet = Math.max(1, Math.min(stackMax, amount));
            is.setAmount(toSet);
            pool.add(is);
        }
        Collections.shuffle(pool);
        int slot = 0;
        for (ItemStack it : pool) {
            if (slot >= inv.getSize()) break;
            inv.setItem(slot++, it);
        }
    }

    public void reload() {
        cache.clear();
    }
}