package com.penguinas.com.eventmanager;

import java.util.Set;
import java.util.HashSet;

public class LicenseManager {
    private final EventManager plugin;
    private final Set<String> allowedKeys = new HashSet<>();
    private boolean licensed = false;
    private String activeKey = "";

    public LicenseManager(EventManager plugin) {
        this.plugin = plugin;
        allowedKeys.add("314314");
        allowedKeys.add("232424");
        allowedKeys.add("242424d");
        allowedKeys.add("40294092049ldksofk");
        allowedKeys.add("4092049dlkaofko");
        loadFromConfig();
    }

    private void loadFromConfig() {
        try {
            String key = plugin.getConfig().getString("license-key", "key").trim();
            if (key.isEmpty()) {
                licensed = false;
                activeKey = "";
                plugin.getLogger().warning("Ключ лицензии не найден в config.yml. Функции плагина отключены до ввода корректного ключа.");
            } else {
                boolean ok = allowedKeys.contains(key);
                licensed = ok;
                activeKey = ok ? key : "";
                if (ok) plugin.getLogger().info("Лицензия принята (ключ загружен из конфига).");
                else {
                    plugin.getLogger().warning("Неверный ключ лицензии в config.yml. Функции плагина отключены до ввода корректного ключа.");
                }
            }
        } catch (Throwable t) {
            licensed = false;
            activeKey = "";
            plugin.getLogger().warning("Не удалось прочитать ключ лицензии из конфига: " + t.getMessage());
        }
    }

    public boolean validateAndSet(String key) {
        if (key == null) return false;
        String k = key.trim();
        if (k.isEmpty()) return false;
        if (allowedKeys.contains(k)) {
            licensed = true;
            activeKey = k;
            try {
                plugin.getConfig().set("license-key", k);
                plugin.saveConfig();
            } catch (Throwable ignored) {}
            plugin.getLogger().info("Ключ лицензии принят.");
            return true;
        } else {
            return false;
        }
    }

    public boolean isLicensed() {
        return licensed;
    }

    public String getActiveKey() {
        return activeKey;
    }
}