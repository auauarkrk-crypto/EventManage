package com.penguinas.com.eventmanager.mechanics;

import com.penguinas.com.eventmanager.EventManager;
import com.penguinas.com.eventmanager.instance.EventInstance;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.entity.Item;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class SpreadingItemsManager implements Listener {
    private final EventManager plugin;
    private final Map<String, BukkitRunnable> activeTasks = new ConcurrentHashMap<>();

    public SpreadingItemsManager(EventManager plugin) {
        this.plugin = plugin;
        Plugin p = plugin;
        p.getServer().getPluginManager().registerEvents(this, p);
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent e) {
        if (e == null) return;
        Inventory inv = e.getInventory();
        if (inv == null) return;
        Object holder = inv.getHolder();
        if (!(holder instanceof BlockState)) return;
        BlockState state = (BlockState) holder;
        Block holderBlock = state.getBlock();
        if (holderBlock == null) return;

        String keyNoWorld = holderBlock.getX() + ":" + holderBlock.getY() + ":" + holderBlock.getZ();
        String keyWithWorld = keyNoWorld + ":" + holderBlock.getWorld().getName();
        EventInstance found = null;
        for (EventInstance ei : plugin.getActiveEvents().values()) {
            try {
                if (ei.getChestIndexMap().containsKey(keyNoWorld) || ei.getChestIndexMap().containsKey(keyWithWorld)) {
                    found = ei;
                    break;
                }
            } catch (Throwable ignored) {}
        }
        if (found == null) return;

        boolean chestWaveEnabled = found.cfg.getBoolean("chest-wave.enabled", false);
        boolean allChestsWave = found.cfg.getBoolean("chest-wave.all-chests", false);
        if (chestWaveEnabled && allChestsWave) {
            e.setCancelled(true);
            return;
        }

        boolean enabled = found.cfg.getBoolean("spreading.enabled", found.cfg.getBoolean("Spreading-Items", false));
        if (!enabled) return;

        e.setCancelled(true);

        if (activeTasks.containsKey(keyNoWorld)) return;

        int itemsPerWave = found.cfg.getInt("spreading.items-per-wave", found.cfg.getInt("Spreading-Items.items-per-wave", 10));
        int interval = found.cfg.getInt("spreading.interval-seconds", found.cfg.getInt("Spreading-Items.interval-seconds", 3));
        int radius = found.cfg.getInt("spreading.radius", found.cfg.getInt("Spreading-Items.radius", 5));

        final Location chestLoc = holderBlock.getLocation();
        final String taskKey = keyNoWorld;

        BukkitRunnable task = new BukkitRunnable() {
            @Override
            public void run() {
                try {
                    Block block = chestLoc.getBlock();
                    if (block == null) { cancelAndCleanup(taskKey); return; }
                    BlockState bs = block.getState();
                    if (!(bs instanceof InventoryHolder)) { cancelAndCleanup(taskKey); return; }
                    Inventory chestInv = ((InventoryHolder) bs).getInventory();
                    if (isInventoryEmpty(chestInv)) { cancelAndCleanup(taskKey); return; }

                    int remaining = Math.max(0, itemsPerWave);
                    ThreadLocalRandom rnd = ThreadLocalRandom.current();
                    World w = chestLoc.getWorld();
                    Location base = chestLoc;

                    for (int slot = 0; slot < chestInv.getSize() && remaining > 0; slot++) {
                        ItemStack is = chestInv.getItem(slot);
                        if (is == null) continue;
                        int take = Math.min(is.getAmount(), remaining);
                        ItemStack drop = is.clone();
                        drop.setAmount(take);
                        int newAmount = is.getAmount() - take;
                        if (newAmount <= 0) chestInv.setItem(slot, null); else { is.setAmount(newAmount); chestInv.setItem(slot, is); }
                        double angle = rnd.nextDouble() * Math.PI * 2.0;
                        double horizSpeed = 0.4 + rnd.nextDouble() * 0.8;
                        double upSpeed = 0.8 + rnd.nextDouble() * 0.6;
                        double dx = Math.cos(angle) * (0.2 + rnd.nextDouble() * radius);
                        double dz = Math.sin(angle) * (0.2 + rnd.nextDouble() * radius);
                        Location dropLoc = base.clone().add(0.5, 1.0, 0.5);
                        Item dropped = null;
                        try { dropped = w.dropItem(dropLoc, drop); } catch (Throwable ignored) {}
                        if (dropped != null) {
                            dropped.setPickupDelay(40);
                            Vector vel = new Vector(Math.cos(angle) * horizSpeed, upSpeed, Math.sin(angle) * horizSpeed);
                            dropped.setVelocity(vel);
                        }
                        remaining -= take;
                    }
                    if (isInventoryEmpty(chestInv)) { cancelAndCleanup(taskKey); return; }
                } catch (Throwable t) {
                    cancelAndCleanup(taskKey);
                }
            }
        };
        activeTasks.put(taskKey, task);
        task.runTaskTimer(plugin, 0L, Math.max(1, interval) * 20L);
    }

    private boolean isInventoryEmpty(Inventory inv) {
        if (inv == null) return true;
        for (ItemStack it : inv.getContents()) if (it != null && it.getAmount() > 0) return false;
        return true;
    }

    private void cancelAndCleanup(String key) {
        BukkitRunnable r = activeTasks.remove(key);
        if (r != null) r.cancel();
    }

    public void stopAll() {
        for (Map.Entry<String, BukkitRunnable> e : new HashMap<>(activeTasks).entrySet()) {
            try { e.getValue().cancel(); } catch (Throwable ignored) {}
        }
        activeTasks.clear();
    }
}