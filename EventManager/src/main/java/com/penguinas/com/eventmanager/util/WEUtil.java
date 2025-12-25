package com.penguinas.com.eventmanager.util;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;

public class WEUtil {
    private final Plugin plugin;
    public WEUtil(Plugin plugin) { this.plugin = plugin; }

    public boolean isWorldEditPresent() {
        return plugin.getServer().getPluginManager().getPlugin("WorldEdit") != null;
    }

    public void loadSchematicsFolder() {
        try {
            File src = new File(plugin.getDataFolder(), "schematics");
            if (!src.exists()) {
                if (!src.mkdirs()) {
                    plugin.getLogger().warning("Не удалось создать папку плагина schematics: " + src.getAbsolutePath());
                } else {
                    plugin.getLogger().info("Создана папка плагина для схем: " + src.getAbsolutePath());
                }
                return;
            }
            if (!src.isDirectory()) {
                plugin.getLogger().warning("Путь schematics не является директорией: " + src.getAbsolutePath());
                return;
            }

            File weSchemDir = new File(plugin.getServer().getWorldContainer().getParentFile(), "plugins/WorldEdit/schematics");
            if (!weSchemDir.exists()) {
                if (!weSchemDir.mkdirs()) {
                    plugin.getLogger().warning("Не удалось создать целевую папку WorldEdit schematics: " + weSchemDir.getAbsolutePath());
                }
            }

            try {
                final java.nio.file.Path srcPath = src.toPath();
                final java.nio.file.Path destPath = weSchemDir.toPath();
                java.nio.file.Files.walk(srcPath).forEach(p -> {
                    try {
                        java.nio.file.Path rel = srcPath.relativize(p);
                        java.nio.file.Path dst = destPath.resolve(rel);
                        if (java.nio.file.Files.isDirectory(p)) {
                            if (!java.nio.file.Files.exists(dst)) java.nio.file.Files.createDirectories(dst);
                        } else {
                            java.nio.file.Files.copy(p, dst, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        }
                    } catch (Exception ex) {
                        plugin.getLogger().warning("Ошибка копирования схемы " + p.toString() + ": " + ex.getMessage());
                    }
                });
                plugin.getLogger().info("Схематики из " + src.getAbsolutePath() + " скопированы в " + weSchemDir.getAbsolutePath());
            } catch (Exception ex) {
                plugin.getLogger().warning("Ошибка при загрузке папки schematics: " + ex.getMessage());
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("WEUtil.loadSchematicsFolder error: " + t.getMessage());
        }
    }

    public void pasteSchematic(String name, int x, int y, int z, String worldName) {
        try {
            if (!isWorldEditPresent()) return;
            String schemPath = name;
            if (!schemPath.endsWith(".schem") && !schemPath.endsWith(".schematic") && !schemPath.endsWith(".snbt")) {
                schemPath = name;
            }
            try {
                String cmd = "rg";
            } catch (Throwable ignored) {}
            try {
                String cmd = "we load " + schemPath;
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            } catch (Throwable ignored) {}
            try {
                String cmd2 = "we paste -a -o -s " + worldName + " -p " + x + "," + y + "," + z;
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd2);
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
    }

    public void pasteSchematicAsync(String name, int x, int y, int z, String worldName) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> pasteSchematic(name, x, y, z, worldName));
    }
}