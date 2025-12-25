package com.penguinas.com.eventmanager.service;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class EventConfigService {
    private final JavaPlugin plugin;
    private final File eventsFolder;

    public EventConfigService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.eventsFolder = new File(plugin.getDataFolder(), "events");
        if (!eventsFolder.exists()) eventsFolder.mkdirs();
    }

    public File getEventsFolder() {
        return eventsFolder;
    }

    public YamlConfiguration loadEvent(String name) {
        File f = new File(eventsFolder, name + ".yml");
        if (!f.exists()) return null;
        return YamlConfiguration.loadConfiguration(f);
    }

    public void saveEvent(String name, YamlConfiguration cfg) throws IOException {
        File f = new File(eventsFolder, name + ".yml");
        cfg.save(f);
    }

    public java.util.List<String> listEventNames() {
        String[] files = eventsFolder.list((dir, filename) -> filename.toLowerCase().endsWith(".yml"));
        if (files == null || files.length == 0) return java.util.Collections.emptyList();
        java.util.Arrays.sort(files, String.CASE_INSENSITIVE_ORDER);
        java.util.List<String> names = new java.util.ArrayList<>(files.length);
        for (String f : files) {
            if (f.endsWith(".yml")) names.add(f.substring(0, f.length() - 4));
            else names.add(f);
        }
        return names;
    }

    public YamlConfiguration createEventFromTemplate(String name) {
        try {
            File f = new File(eventsFolder, name + ".yml");
            String yaml = defaultEventTemplate(name);
            Files.write(f.toPath(), yaml.getBytes(StandardCharsets.UTF_8));
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to write event template for " + name + ": " + t.getMessage());
        }
        return loadEvent(name);
    }

    private String defaultEventTemplate(String name) {
        String d = name;
        StringBuilder sb = new StringBuilder();
        sb.append("name: ").append(d).append("\n");
        sb.append("display-name: ").append(d).append("\n");
        sb.append("world: world\n\n");
        sb.append("duration-seconds: 300\n");
        sb.append("open-delay-seconds: 120\n");
        sb.append("reward-amount: 200\n\n");
        sb.append("schematic-enabled: false\n");
        sb.append("schematic: default.schem\n");
        sb.append("schematic-undo-radius: 30\n\n");
        sb.append("drop-on-open: false\n");
        sb.append("drop-radius: 15\n\n");
        sb.append("chest-material: STONE\n");
        sb.append("chest-count: 1\n");
        sb.append("chest-offsets:\n");
        sb.append("  - x: 0\n");
        sb.append("    y: 0\n");
        sb.append("    z: 0\n\n");
        sb.append("inventory-slots: 54\n\n");
        sb.append("chest-wave:\n");
        sb.append("  enabled: false\n");
        sb.append("  per-chest: true\n");
        sb.append("  all-chests: false\n");
        sb.append("  waves: 3\n");
        sb.append("  items-per-wave: 5\n");
        sb.append("  interval-seconds: 5\n");
        sb.append("  remove-on-drop: true\n\n");
        sb.append("spreading:\n");
        sb.append("  enabled: false\n");
        sb.append("  items-per-wave: 10\n");
        sb.append("  interval-seconds: 3\n");
        sb.append("  radius: 5\n\n");
        sb.append("bossbar:\n");
        sb.append("  bossbar-enabled: true\n");
        sb.append("  bossbar-open-format: '&b%name% &7| &fОткрытие через &6%seconds% сек.'\n");
        sb.append("  bossbar-color: YELLOW\n");
        sb.append("  bossbar-style: SEGMENTED_12\n");
        sb.append("  radius-show-bossbar-open: 200\n");
        sb.append("  show-to-all-open: false\n\n");
        sb.append("  bossbar-remove-format: '&b%name% &7| &fУдаляется через &a%seconds_remove% сек. | Координаты X:%x% Y:%y% Z:%z%'\n");
        sb.append("  bossbar-color-remove: GREEN\n");
        sb.append("  bossbar-style-remove: SEGMENTED_12\n");
        sb.append("  show-to-all-remove: true\n");
        sb.append("  radius-show-bossbar-remove: 0\n\n");
        sb.append("hologram:\n");
        sb.append("  holograms-enabled: true\n");
        sb.append("  hologram-offset:\n");
        sb.append("    x: 0.5\n");
        sb.append("    y: 1.75\n");
        sb.append("    z: 0.5\n");
        sb.append("  line-spacing: 0.25\n");
        sb.append("  start:\n");
        sb.append("    - '%display-name%'\n");
        sb.append("    - '&fИвент сейчас &cзакрыт!'\n");
        sb.append("    - '&fОткроется через &b%seconds% сек.'\n");
        sb.append("  remove:\n");
        sb.append("    - '%display-name%'\n");
        sb.append("    - '&fИвент сейчас &aОТКРЫТ!'\n");
        sb.append("    - '&fИвент заканчивается через &b%seconds_remove% сек.'\n\n");
        sb.append("actions:\n");
        sb.append("  reward:\n");
        sb.append("    - '[CONSOLE] eco give %player_name% %reward_amount%'\n\n");
        sb.append("worlds:\n");
        sb.append("  - world\n\n");
        sb.append("spawn-radius:\n");
        sb.append("  min-x: -100\n");
        sb.append("  max-x: 100\n");
        sb.append("  min-z: -100\n");
        sb.append("  max-z: 100\n\n");
        sb.append("height:\n");
        sb.append("  min-y: 40\n");
        sb.append("  max-y: 100\n\n");
        sb.append("allowed-biomes: []\n\n");
        sb.append("spawn:\n");
        sb.append("  max-tries: 75\n");
        sb.append("  surface-only: true\n\n");
        sb.append("messages:\n");
        sb.append("  cannot-open: '&cСундук ещё не открыт! Ожидайте %seconds% сек.'\n");
        sb.append("  cannot-open-sound: ENTITY_VILLAGER_NO\n");
        sb.append("  preannounce:\n");
        sb.append("    - \"§6[§e★ ИВЕНТ §6] §fИвент §b%name% §fстартует через §c%minutes% МИНУТУ§f!\"\n");
        sb.append("  start:\n");
        sb.append("    - \"§6[§e★ ИВЕНТ §6] §fИвент §b%name% §fначался!\"\n");
        sb.append("    - \"§aЛут находится по координатам: §eX: %x% §7| §eY: %y% §7| §eZ: %z%\"\n");
        sb.append("    - \"§7Мир: §b%world%\"\n");
        sb.append("    - \"§7Ивент длится: §b%duration_minutes% минут§7. Лутайте все!\"\n");
        sb.append("  open:\n");
        sb.append("    - \"§6[§e★ ИВЕНТ §6] §fИвент §b%name% §aоткрыт!\"\n");
        sb.append("    - \"§fЛут находится по координатам: §bX: %x% §7| §eY: %y% §7| §eZ: %z%\"\n");
        sb.append("    - \"§fМир: §b%world%\"\n");
        sb.append("    - \"§fИвент закончится через: §c%seconds_remove% сек.§f. Лутайте все!\"\n");
        sb.append("  finish:\n");
        sb.append("    - \"§6[§e★ ИВЕНТ §6] §fИвент §b%name% §fзавершён!\"\n\n");
        sb.append("setting:\n");
        sb.append("  offsets:\n");
        sb.append("    x: 0\n");
        sb.append("    y: 3\n");
        sb.append("    z: 0\n");
        sb.append("  center:\n");
        sb.append("    x: 0.0\n");
        sb.append("    z: 0.0\n");
        sb.append("  radius: 7500\n");
        sb.append("  max-y: 100\n");
        sb.append("  min-y: 40\n");
        sb.append("  region-radius:\n");
        sb.append("    x: 35\n");
        sb.append("    y: 255\n");
        sb.append("    z: 35\n");
        sb.append("  white-list-blocks:\n");
        sb.append("    - GRASS_BLOCK\n");
        sb.append("    - DIRT\n");
        sb.append("    - SAND\n");
        sb.append("    - SANDSTONE\n");
        sb.append("  white-list-biomes:\n");
        sb.append("    - PLAINS\n");
        sb.append("    - SAVANNA\n");
        sb.append("  flags:\n");
        sb.append("    - chorus-fruit-teleport allow\n");
        sb.append("    - creeper-explosion deny\n");
        sb.append("    - pistons deny\n");
        sb.append("    - wither-damage deny\n");
        sb.append("    - mob-damage allow\n");
        sb.append("    - tnt deny\n");
        sb.append("    - snowman-trails allow\n");
        sb.append("    - exp-drops allow\n");
        sb.append("    - potion-splash allow\n");
        sb.append("    - damage-animals allow\n");
        sb.append("    - ghast-fireball deny\n");
        sb.append("    - pvp allow\n");
        sb.append("    - mob-spawning allow\n");
        return sb.toString();
    }
}