package com.penguinas.com.eventmanager.listener;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public class EditorSessions {
    private static final Map<UUID, String> lootEditors = new ConcurrentHashMap<>();
    private static final Map<UUID, String> chanceEditors = new ConcurrentHashMap<>();

    public static void openLootEditor(UUID player, String eventName) {
        if (player == null || eventName == null) return;
        lootEditors.put(player, eventName);
    }

    public static void openChanceEditor(UUID player, String eventName) {
        if (player == null || eventName == null) return;
        chanceEditors.put(player, eventName);
    }

    public static String takeLootEditor(UUID player) {
        if (player == null) return null;
        return lootEditors.remove(player);
    }

    public static String takeChanceEditor(UUID player) {
        if (player == null) return null;
        return chanceEditors.remove(player);
    }

    public static String peekLootEditor(UUID player) {
        if (player == null) return null;
        return lootEditors.get(player);
    }

    public static String peekChanceEditor(UUID player) {
        if (player == null) return null;
        return chanceEditors.get(player);
    }

    public static boolean isLootEditorOpen(UUID player) {
        if (player == null) return false;
        return lootEditors.containsKey(player);
    }

    public static boolean isChanceEditorOpen(UUID player) {
        if (player == null) return false;
        return chanceEditors.containsKey(player);
    }
}