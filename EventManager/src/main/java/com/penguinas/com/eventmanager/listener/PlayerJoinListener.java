package com.penguinas.com.eventmanager.listener;

import com.penguinas.com.eventmanager.EventManager;
import com.penguinas.com.eventmanager.instance.EventInstance;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.entity.Player;

public class PlayerJoinListener implements Listener {
    private final EventManager plugin;

    public PlayerJoinListener(EventManager plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        for (EventInstance ei : plugin.getActiveEvents().values()) {
            try { ei.onPlayerJoin(p); } catch (Throwable ignored) {}
        }
    }
}