package com.penguinas.com.eventmanager;

import com.penguinas.com.eventmanager.instance.EventInstance;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.List;

public class ActionExecutor {
    public static void executeActions(Plugin plugin, List<String> actions, EventInstance instance, Player player) {
        if (actions == null) return;
        for (String a : actions) {
            String act = a == null ? "" : a.trim();
            act = act.replace("%name%", instance == null ? "" : instance.name);
            act = act.replace("%x%", instance == null || instance.getCenter() == null ? "" : String.valueOf(instance.getCenter().getBlockX()));
            act = act.replace("%y%", instance == null || instance.getCenter() == null ? "" : String.valueOf(instance.getCenter().getBlockY()));
            act = act.replace("%z%", instance == null || instance.getCenter() == null ? "" : String.valueOf(instance.getCenter().getBlockZ()));
            act = act.replace("%world%", instance == null || instance.getCenter() == null ? "" : instance.getCenter().getWorld().getName());
            act = act.replace("%timestamp%", instance == null ? "" : instance.getId().replace("event_",""));
            int rewardAmount = 0;
            if (instance != null) rewardAmount = instance.cfg.getInt("reward-amount", plugin.getConfig().getInt("default-event.reward-amount", 0));
            act = act.replace("%reward_amount%", String.valueOf(rewardAmount));
            if (player != null) act = act.replace("%player_name%", player.getName());

            if (act.startsWith("[CONSOLE]")) {
                String cmd = act.substring(9).trim();
                Bukkit.getServer().dispatchCommand(Bukkit.getConsoleSender(), cmd);
            } else if (act.startsWith("[COMMAND]")) {
                String cmd = act.substring(9).trim();
                Bukkit.getServer().dispatchCommand(Bukkit.getConsoleSender(), cmd);
            } else if (act.startsWith("[SOUND]")) {
                String s = act.substring(7).trim();
                try {
                    Sound sound = Sound.valueOf(s.toUpperCase().replace('.','_'));
                    if (instance != null && instance.getCenter() != null) {
                        Location l = instance.getCenter();
                        l.getWorld().playSound(l, sound, 1.0f, 1.0f);
                    } else {
                        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p.getLocation(), sound, 1.0f, 1.0f);
                    }
                } catch (Exception ignored) {}
            } else if (act.startsWith("[TITLE]")) {
                String title = act.substring(7).trim();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendTitle(title, "", 10, 70, 20);
                }
            } else if (act.startsWith("[BOSSBAR]")) {
                String cmd = act.substring(9).trim();
                if (cmd.equalsIgnoreCase("hide") && instance != null && instance.bossBar != null) {
                    instance.bossBar.removeAll();
                }
            } else if (act.startsWith("[HOLOGRAM]")) {
                String cmd = act.substring(10).trim();
                if (cmd.startsWith("remove")) {
                    String target = cmd.substring(6).trim();
                    if (instance != null) instance.removeHologramsMatching(target);
                }
            } else if (act.startsWith("[HOLOGRAM_CREATE]")) {
                String param = act.substring(15).trim();
                if (instance != null) {
                    final EventInstance inst = instance;
                    if (param.isEmpty()) {
                        Bukkit.getScheduler().runTask(plugin, () -> inst.createHologramAtCenter(null));
                    } else {
                        List<String> lines = Arrays.asList(param.split("\\|"));
                        Bukkit.getScheduler().runTask(plugin, () -> inst.createHologramAtCenter(lines));
                    }
                }
            } else if (act.startsWith("[PLACE_BLOCK]")) {
                String param = act.substring(12).trim();
                if (instance != null) {
                    final EventInstance inst = instance;
                    final String matName = param.isEmpty() ? inst.cfg.getString("chest-material", plugin.getConfig().getString("default-event.chest-material", "STONE")) : param;
                    Bukkit.getScheduler().runTask(plugin, () -> inst.placeBlockAtCenter(matName));
                }
            } else if (act.startsWith("[OPEN]")) {
                if (instance != null) {
                    final EventInstance inst = instance;
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (player != null) inst.openForPlayer(player);
                    });
                }
            } else if (act.startsWith("[BROADCAST]")) {
                String msg = act.substring(11).trim();
                msg = msg.replace("%name%", instance == null ? "" : instance.name);
                msg = msg.replace("%x%", instance == null || instance.getCenter() == null ? "" : String.valueOf(instance.getCenter().getBlockX()));
                msg = msg.replace("%y%", instance == null || instance.getCenter() == null ? "" : String.valueOf(instance.getCenter().getBlockY()));
                msg = msg.replace("%z%", instance == null || instance.getCenter() == null ? "" : String.valueOf(instance.getCenter().getBlockZ()));
                msg = msg.replace("%reward_amount%", String.valueOf(rewardAmount));
                if (player != null) msg = msg.replace("%player_name%", player.getName());
                Bukkit.broadcastMessage(msg);
            }
        }
    }
}