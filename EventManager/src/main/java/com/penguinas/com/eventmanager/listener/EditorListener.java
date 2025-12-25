package com.penguinas.com.eventmanager.listener;

import com.penguinas.com.eventmanager.EventManager;
import com.penguinas.com.eventmanager.loot.LootItem;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class EditorListener implements Listener {
    private final EventManager plugin;

    public EditorListener(EventManager plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (e.getWhoClicked() == null) return;
        Player player = (Player) e.getWhoClicked();
        UUID uid = player.getUniqueId();

        String sessionChance = EditorSessions.peekChanceEditor(uid);
        boolean titleChance = e.getView() != null && e.getView().getTitle() != null && e.getView().getTitle().startsWith("Настройка Шансов Лута: ");
        if (sessionChance == null && !titleChance) {
            String sessionLoot = EditorSessions.peekLootEditor(uid);
            boolean titleLoot = e.getView() != null && e.getView().getTitle() != null && e.getView().getTitle().startsWith("Настройка Лута: ");
            if (sessionLoot == null && !titleLoot) return;
            String name = sessionLoot != null ? sessionLoot : e.getView().getTitle().substring("Настройка Лута: ".length());
            scheduleSaveLoot(player, name);
            return;
        }

        e.setCancelled(true);

        String name = sessionChance != null ? sessionChance : e.getView().getTitle().substring("Настройка Шансов Лута: ".length());
        int raw = e.getRawSlot();
        Inventory top = e.getView().getTopInventory();
        if (top == null) return;
        if (raw < 0 || raw >= top.getSize()) return;

        ItemStack clicked = e.getCurrentItem();
        if (clicked == null) return;

        ClickType ct = e.getClick();
        int delta = 0;
        if (ct == ClickType.RIGHT) delta = 1;
        else if (ct == ClickType.SHIFT_RIGHT) delta = 10;
        else if (ct == ClickType.LEFT) delta = -1;
        else if (ct == ClickType.SHIFT_LEFT) delta = -10;
        else return;

        ItemMeta meta = clicked.getItemMeta();
        List<String> existingLore = meta != null && meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        List<String> originalLore = stripControlLines(existingLore);

        int current = 100;
        String chanceLine = findChanceLine(existingLore);
        if (chanceLine == null) chanceLine = findChanceLine(originalLore);
        if (chanceLine != null) {
            String num = chanceLine.replaceAll("[^0-9]", "");
            try { if (!num.isEmpty()) current = Integer.parseInt(num); } catch (Exception ignored) {}
        }

        int next = Math.max(0, Math.min(100, current + delta));

        List<String> newLore = new ArrayList<>();
        if (!originalLore.isEmpty()) newLore.addAll(originalLore);
        newLore.add("§aПКМ +1%");
        newLore.add("§aSHIFT+ПКМ +10%");
        newLore.add("§cЛКМ -1%");
        newLore.add("§cSHIFT+ЛКМ -10%");
        newLore.add("§fШанс: " + next + "%");

        if (meta == null) meta = clicked.getItemMeta();
        meta.setLore(newLore);
        clicked.setItemMeta(meta);
        top.setItem(raw, clicked);

        saveChanceNow(player, name);
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() == null) return;
        Player player = (Player) e.getWhoClicked();
        UUID uid = player.getUniqueId();
        String sessionChance = EditorSessions.peekChanceEditor(uid);
        boolean titleChance = e.getView() != null && e.getView().getTitle() != null && e.getView().getTitle().startsWith("Настройка Шансов Лута: ");
        if (sessionChance == null && !titleChance) return;
        e.setCancelled(true);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent e) {
        if (e.getPlayer() == null) return;
        Player player = (Player) e.getPlayer();
        UUID uid = player.getUniqueId();

        String lootName = EditorSessions.takeLootEditor(uid);
        if (lootName != null) {
            List<LootItem> out = toLootList(e.getInventory());
            if (plugin.getLootManager() != null) plugin.getLootManager().saveLootFor(lootName, out);
            return;
        }

        String chanceName = EditorSessions.takeChanceEditor(uid);
        if (chanceName != null) {
            List<LootItem> out = toLootListWithChancesUsingOriginal(chanceName, e.getInventory());
            if (plugin.getLootManager() != null) plugin.getLootManager().saveLootFor(chanceName, out);
            return;
        }

        if (e.getView() == null || e.getView().getTitle() == null) return;
        String title = e.getView().getTitle();
        if (title.startsWith("Настройка Лута: ")) {
            String evt = title.substring("Настройка Лута: ".length());
            List<LootItem> out = toLootList(e.getInventory());
            if (plugin.getLootManager() != null) plugin.getLootManager().saveLootFor(evt, out);
        } else if (title.startsWith("Настройка Шансов Лута: ")) {
            String chName = title.substring("Настройка Шансов Лута: ".length());
            List<LootItem> out = toLootListWithChancesUsingOriginal(chName, e.getInventory());
            if (plugin.getLootManager() != null) plugin.getLootManager().saveLootFor(chName, out);
        }
    }

    private void scheduleSaveLoot(Player player, String name) {
        if (player == null || name == null) return;
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            Inventory top = player.getOpenInventory() == null ? null : player.getOpenInventory().getTopInventory();
            if (top == null) return;
            List<LootItem> out = toLootList(top);
            if (plugin.getLootManager() != null) plugin.getLootManager().saveLootFor(name, out);
        }, 1L);
    }

    private void saveChanceNow(Player player, String name) {
        if (player == null || name == null) return;
        Inventory top = player.getOpenInventory() == null ? null : player.getOpenInventory().getTopInventory();
        if (top == null) return;
        List<LootItem> out = toLootListWithChancesUsingOriginal(name, top);
        if (plugin.getLootManager() != null) plugin.getLootManager().saveLootFor(name, out);
    }

    private List<LootItem> toLootList(Inventory inv) {
        List<LootItem> out = new ArrayList<>();
        if (inv == null) return out;
        for (ItemStack it : inv.getContents()) {
            if (it == null) continue;
            LootItem li = new LootItem();
            li.minAmount = Math.max(1, it.getAmount());
            li.item = it.clone();
            li.chance = 100;
            li.maxAmount = it.getMaxStackSize();
            li.randomAmount = false;
            out.add(li);
        }
        return out;
    }

    private List<LootItem> toLootListWithChancesUsingOriginal(String eventName, Inventory inv) {
        List<LootItem> out = new ArrayList<>();
        if (inv == null) return out;
        List<LootItem> original = plugin.getLootManager() != null ? plugin.getLootManager().getLootFor(eventName) : new ArrayList<>();
        ItemStack[] contents = inv.getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack displayed = contents[i];
            int chance = 100;
            if (displayed != null && displayed.getItemMeta() != null && displayed.getItemMeta().hasLore()) {
                String chanceLine = findChanceLine(displayed.getItemMeta().getLore());
                if (chanceLine != null) {
                    String num = chanceLine.replaceAll("[^0-9]", "");
                    try { if (!num.isEmpty()) chance = Integer.parseInt(num); } catch (Exception ignored) {}
                }
            }
            LootItem base = i < original.size() ? original.get(i) : null;
            LootItem li = new LootItem();
            if (base != null && base.item != null) li.item = base.item.clone();
            else if (displayed != null) li.item = displayed.clone();
            else li.item = null;
            li.minAmount = base != null ? base.minAmount : (displayed == null ? 1 : Math.max(1, displayed.getAmount()));
            li.maxAmount = base != null ? base.maxAmount : (displayed == null ? 1 : displayed.getMaxStackSize());
            li.randomAmount = base != null && base.randomAmount;
            li.chance = Math.max(0, Math.min(100, chance));
            out.add(li);
        }
        return out;
    }

    private List<String> stripControlLines(List<String> lore) {
        if (lore == null) return new ArrayList<>();
        List<String> res = new ArrayList<>();
        for (String l : lore) {
            if (l == null) continue;
            String s = stripColors(l).trim().toLowerCase();
            if (s.contains("right-click") || s.contains("left-click") || s.contains("shift+right-click") || s.contains("shift+left-click")
                    || s.contains("пкм") || s.contains("лкм") || s.contains("shift") || s.startsWith("шанс") || s.startsWith("chance")) continue;
            res.add(l);
        }
        return res;
    }

    private String findChanceLine(List<String> lore) {
        if (lore == null) return null;
        for (int i = lore.size() - 1; i >= 0; i--) {
            String l = lore.get(i);
            if (l == null) continue;
            String s = stripColors(l).trim().toLowerCase();
            if (s.startsWith("шанс") || s.startsWith("chance")) return l;
        }
        return null;
    }

    private String stripColors(String s) {
        return s == null ? "" : s.replaceAll("§[0-9A-FK-ORa-fk-or]", "");
    }
}