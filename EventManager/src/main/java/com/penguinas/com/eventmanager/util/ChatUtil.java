package com.penguinas.com.eventmanager.util;

import org.bukkit.ChatColor;

import java.util.List;
import java.util.ArrayList;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

public class ChatUtil {
    private static final Pattern HEX_PATTERN = Pattern.compile("(?i)(?:&#|#)([0-9a-f]{6})");

    public static String colorize(String input) {
        if (input == null) return "";
        Matcher m = HEX_PATTERN.matcher(input);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String hex = m.group(1).toLowerCase();
            StringBuilder repl = new StringBuilder("§x");
            for (char c : hex.toCharArray()) {
                repl.append('§').append(c);
            }
            m.appendReplacement(sb, repl.toString());
        }
        m.appendTail(sb);
        return ChatColor.translateAlternateColorCodes('&', sb.toString());
    }

    public static List<String> colorizeLines(List<String> lines) {
        if (lines == null) return new ArrayList<>();
        List<String> out = new ArrayList<>(lines.size());
        for (String l : lines) out.add(colorize(l));
        return out;
    }
}