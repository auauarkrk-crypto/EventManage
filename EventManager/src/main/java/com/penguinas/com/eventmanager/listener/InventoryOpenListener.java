package com.penguinas.com.eventmanager.listener;

import com.penguinas.com.eventmanager.EventManager;
import com.penguinas.com.eventmanager.instance.EventInstance;
import com.penguinas.com.eventmanager.util.ChatUtil;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.Sound;
import org.bukkit.inventory.Inventory;
import org.bukkit.Bukkit;
import org.bukkit.block.Chest;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public class InventoryOpenListener implements Listener {
    private final EventManager plugin;

    public InventoryOpenListener(EventManager plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent e) {
        HumanEntity he = e.getPlayer();
        if (!(he instanceof Player)) return;
        Player p = (Player) he;
        if (e.getInventory() == null) return;
        Location invLoc = e.getInventory().getLocation();
        if (invLoc == null) return;
        Block invBlock = invLoc.getBlock();

        for (Map.Entry<String, EventInstance> en : plugin.getActiveEvents().entrySet()) {
            EventInstance ei = en.getValue();
            if (ei.getChestLocations() == null || ei.getChestLocations().isEmpty()) continue;
            String key = invBlock.getX() + ":" + invBlock.getY() + ":" + invBlock.getZ();
            Integer idx = ei.getChestIndexMap().get(key);
            if (idx == null) continue;
            if (!ei.isOpened()) {
                e.setCancelled(true);
                int left = ei.openDelaySeconds - ei.openElapsed;
                if (left < 0) left = 0;
                String template = ei.cfg.contains("messages.cannot-open") ? ei.cfg.getString("messages.cannot-open")
                        : plugin.getConfig().getString("messages.cannot-open", "&cСундук ещё не открыт! Ожидайте %seconds% сек.");
                String msg = ei.format(template, left, p);
                p.sendMessage(msg);
                String soundName = ei.cfg.contains("messages.cannot-open-sound") ? ei.cfg.getString("messages.cannot-open-sound")
                        : plugin.getConfig().getString("messages.cannot-open-sound", "ENTITY_VILLAGER_NO");
                try {
                    Sound s = Sound.valueOf(soundName.toUpperCase());
                    p.playSound(p.getLocation(), s, 1.0f, 1.0f);
                } catch (Throwable ignored) {}
                return;
            } else {
                e.setCancelled(true);
                Inventory shared = null;
                if (idx < ei.getChestInventories().size()) shared = ei.getChestInventories().get(idx);
                if (shared != null) {
                    boolean drop = ei.cfg.getBoolean("drop-on-open", plugin.getConfig().getBoolean("default-event.drop-on-open", false));
                    if (drop) {
                        ItemStack[] contents = shared.getContents();
                        for (ItemStack it : contents) {
                            if (it == null) continue;
                            invBlock.getWorld().dropItemNaturally(invBlock.getLocation().clone().add(0.0, 1.0, 0.0), it.clone())
                                    .setVelocity(new org.bukkit.util.Vector((Math.random()-0.5)*2.0, Math.random()*0.5+0.1, (Math.random()-0.5)*2.0));
                        }
                        shared.clear();
                        if (invBlock.getState() instanceof Chest) {
                            try {
                                Chest ch = (Chest) invBlock.getState();
                                ch.getBlockInventory().clear();
                            } catch (Throwable ignored) {}
                        }
                    }
                    p.openInventory(shared);
                    return;
                } else {
                    if (invBlock.getState() instanceof Chest) {
                        return;
                    } else {
                        e.setCancelled(true);
                        return;
                    }
                }
            }
        }
    }
}