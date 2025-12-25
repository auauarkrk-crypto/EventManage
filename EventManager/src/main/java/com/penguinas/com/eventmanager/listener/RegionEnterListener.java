package com.penguinas.com.eventmanager.listener;

import com.penguinas.com.eventmanager.EventManager;
import com.penguinas.com.eventmanager.instance.EventInstance;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.Map;

public class RegionEnterListener implements Listener {
    private final EventManager plugin;

    public RegionEnterListener(EventManager plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent e) {
        if (e.getFrom() == null || e.getTo() == null) return;
        if (e.getFrom().getBlockX() == e.getTo().getBlockX()
                && e.getFrom().getBlockY() == e.getTo().getBlockY()
                && e.getFrom().getBlockZ() == e.getTo().getBlockZ()) return;
        Player p = e.getPlayer();
        Location loc = p.getLocation();
        checkAndMark(loc, p);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Location loc = p.getLocation();
        checkAndMark(loc, p);
    }

    private void checkAndMark(Location loc, Player p) {
        for (Map.Entry<String, EventInstance> en : plugin.getActiveEvents().entrySet()) {
            EventInstance ei = en.getValue();
            if (ei == null) continue;
            if (ei.center == null) continue;
            if (!loc.getWorld().equals(ei.center.getWorld())) continue;
            int regionRx = ei.cfg.getInt("setting.region-radius.x", plugin.getConfig().getInt("default-event.region-radius.x", 35));
            int regionRy = ei.cfg.getInt("setting.region-radius.y", plugin.getConfig().getInt("default-event.region-radius.y", 255));
            int regionRz = ei.cfg.getInt("setting.region-radius.z", plugin.getConfig().getInt("default-event.region-radius.z", 35));
            double dx = Math.abs(loc.getX() - ei.center.getX());
            double dy = Math.abs(loc.getY() - ei.center.getY());
            double dz = Math.abs(loc.getZ() - ei.center.getZ());
            if (dx <= regionRx && dy <= (regionRy / 2.0) && dz <= regionRz) {
                try { ei.markPlayerPresent(p.getUniqueId()); } catch (Throwable ignored) {}
            }
        }
    }
}