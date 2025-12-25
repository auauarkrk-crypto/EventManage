package com.penguinas.com.eventmanager;

import com.penguinas.com.eventmanager.commands.EveCommand;
import com.penguinas.com.eventmanager.instance.EventInstance;
import com.penguinas.com.eventmanager.mechanics.SpreadingItemsManager;
import com.penguinas.com.eventmanager.service.EventConfigService;
import com.penguinas.com.eventmanager.loot.LootManager;
import com.penguinas.com.eventmanager.listener.EditorListener;
import com.penguinas.com.eventmanager.util.WEUtil;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class EventManager extends JavaPlugin {
    private EventConfigService configService;
    private LicenseManager licenseManager;
    private LootManager lootManager;
    private SpreadingItemsManager spreadingItemsManager;
    private final Map<String, EventInstance> activeEvents = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!getDataFolder().exists()) {
            if (!getDataFolder().mkdirs()) getLogger().warning("Не удалось создать папку плагина: " + getDataFolder().getAbsolutePath());
        }
        configService = new EventConfigService(this);
        licenseManager = new LicenseManager(this);
        if (!licenseManager.isLicensed()) {
            getLogger().warning("Плагин не активирован. Ограниченная функциональность до ввода корректного ключа (используйте /eve key <ключ>).");
        } else {
            getLogger().info("Проверка лицензии пройдена.");
        }
        try {
            lootManager = new LootManager(this);
            getLogger().info("LootManager инициализирован.");
        } catch (Throwable t) {
            getLogger().warning("Не удалось инициализировать LootManager: " + t.getMessage());
            lootManager = null;
        }
        try {
            EveCommand cmd = new EveCommand(this);
            if (getCommand("eve") != null) getCommand("eve").setExecutor(cmd);
            getLogger().info("Команда /eve зарегистрирована.");
        } catch (Throwable t) {
            getLogger().warning("Не удалось зарегистрировать команду /eve: " + t.getMessage());
        }
        try {
            getServer().getPluginManager().registerEvents(new EditorListener(this), this);
            getLogger().info("EditorListener зарегистрирован.");
        } catch (Throwable t) {
            getLogger().warning("Не удалось регистрировать EditorListener: " + t.getMessage());
        }
        try {
            spreadingItemsManager = new SpreadingItemsManager(this);
            getLogger().info("SpreadingItemsManager инициализирован.");
        } catch (Throwable t) {
            getLogger().warning("Не удалось инициализировать SpreadingItemsManager: " + t.getMessage());
            spreadingItemsManager = null;
        }
        try {
            WEUtil we = new WEUtil(this);
            we.loadSchematicsFolder();
        } catch (Throwable ignored) {}
        getLogger().info("EventManager включён.");
    }

    @Override
    public void onDisable() {
        try {
            for (EventInstance ei : activeEvents.values()) {
                try { if (ei != null) ei.stop(); } catch (Throwable ignored) {}
            }
            activeEvents.clear();
        } catch (Throwable t) {
            getLogger().warning("Ошибка при остановке активных ивентов: " + t.getMessage());
        }
        try { if (spreadingItemsManager != null) spreadingItemsManager.stopAll(); } catch (Throwable ignored) {}
        getLogger().info("EventManager выключен.");
    }

    public EventConfigService getConfigService() {
        return configService;
    }

    public LootManager getLootManager() {
        return lootManager;
    }

    public LicenseManager getLicenseManager() {
        return licenseManager;
    }

    public boolean isLicensed() {
        return licenseManager != null && licenseManager.isLicensed();
    }

    public Map<String, EventInstance> getActiveEvents() {
        return activeEvents;
    }

    public EventInstance spawnEvent(String name) {
        if (name == null || name.isEmpty()) return null;
        YamlConfiguration cfg = configService.loadEvent(name);
        if (cfg == null) {
            getLogger().warning("Конфигурация ивента не найдена: " + name);
            return null;
        }
        try {
            EventInstance ei = new EventInstance(this, name, cfg);
            addActive(ei.getId(), ei);
            ei.start();
            getLogger().info("Ивент запущен: '" + name + "' id=" + ei.getId());
            return ei;
        } catch (Throwable t) {
            getLogger().warning("Не удалось запустить ивент " + name + ": " + t.getMessage());
            return null;
        }
    }

    public void addActive(String id, EventInstance instance) {
        if (id == null || instance == null) return;
        activeEvents.put(id, instance);
    }

    public void removeActive(String id) {
        if (id == null) return;
        EventInstance removed = activeEvents.remove(id);
        if (removed != null) {
            getLogger().info("Ивент удалён из активных: " + id);
        }
    }
}