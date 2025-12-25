package com.penguinas.com.eventmanager.task;

import com.penguinas.com.eventmanager.EventManager;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitRunnable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class AutoEventScheduler {
    private final EventManager plugin;
    private BukkitRunnable runner;
    private final Random rnd = new Random();

    public AutoEventScheduler(EventManager plugin) {
        this.plugin = plugin;
    }

    public void start() {
        int intervalMinutes = plugin.getConfig().getInt("auto-event.interval-minutes", 45);
        int preMinutes = plugin.getConfig().getInt("auto-event.preannounce-minutes", 1);
        long intervalTicks = intervalMinutes * 60L * 20L;
        runner = new BukkitRunnable() {
            @Override
            public void run() {
                if (!plugin.getConfig().getBoolean("auto-event.enabled", true)) return;
                List<String> names = new ArrayList<>(plugin.getConfigService().listEventNames());
                if (names.isEmpty()) return;
                String name = names.get(rnd.nextInt(names.size()));
                if (preMinutes > 0) {
                    String fmt = plugin.getConfig().getString("auto-event.next-event-format");
                    if (fmt == null) fmt = "§6[§e★ ИВЕНТ §6] §fИвент §b%name% §fстартует через §c%minutes% МИНУТУ§f!";
                    String message = fmt.replace("%name%", name).replace("%minutes%", String.valueOf(preMinutes));
                    Bukkit.broadcastMessage(message);
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            plugin.spawnEvent(name);
                        }
                    }.runTaskLater(plugin, preMinutes * 60L * 20L);
                } else {
                    plugin.spawnEvent(name);
                }
            }
        };
        runner.runTaskTimer(plugin, 20L, intervalTicks);
    }

    public void stop() {
        if (runner != null) runner.cancel();
    }
}