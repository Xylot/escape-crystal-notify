package com.escapecrystalnotify.util;

import java.util.HashSet;
import java.util.Set;

public final class IdParser {
    private IdParser() { }

    public static Set<Integer> parseIds(String text) {
        Set<Integer> ids = new HashSet<>();
        if (text == null) return ids;
        for (String token : text.split("(?U)[,\\s]+")) {
            try {
                int id = Integer.parseInt(token);
                if (id >= 0) ids.add(id);
            } catch (NumberFormatException ignored) {
                // Ignore incomplete or invalid entries while editing the settings.
            }
        }
        return ids;
    }

}
