package com.createcrafttacz.config;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * One line of a config file. The files are valid TOML, but a TOML parser rejects a whole file because of one forgotten
 * quote. This reads every line on its own and only looks at the words in it, so {@code iron_ingot: create:brass_ingot}
 * means the same as {@code iron_ingot = "create:brass_ingot"}.
 *
 * @param own   the player's part of the line, exactly as they wrote it
 * @param note  the mod's part, which is everything after a double #
 * @param words the names and numbers in the player's part, without comments
 */
record ConfigLine(String own, String note, List<String> words) {
    /** With a single # starts a comment, except when it is an item tag like #minecraft:logs. */
    private static final Pattern TAG = Pattern.compile("#[a-z0-9_.-]+:[a-z0-9_./-]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern BETWEEN_WORDS = Pattern.compile("[\\s,;|=\"'`(){}\\[\\]]+");
    private static final Pattern FILLER = Pattern.compile("|or|and", Pattern.CASE_INSENSITIVE);

    static ConfigLine parse(String line) {
        int note = line.indexOf("##");
        String own = (note < 0 ? line : line.substring(0, note)).stripTrailing();
        return new ConfigLine(own, note < 0 ? "" : line.substring(note + 2).strip(), words(withoutComment(own)));
    }

    boolean isBlank() {
        return own.isBlank();
    }

    boolean isComment() {
        return own.stripLeading().startsWith("#");
    }

    /** Whether this is the name of a recipe, like {@code [gun.ak47]}. */
    boolean isHeader() {
        return own.stripLeading().startsWith("[");
    }

    /** {@code gun.ak47} for the line {@code [gun.ak47] # my favourite}. */
    String header() {
        return withoutComment(own).replaceAll("^[\\s\\[]+|[\\s\\]]+$", "");
    }

    private static String withoutComment(String own) {
        if (own.stripLeading().startsWith("#")) {
            return "";
        }
        boolean quoted = false;
        for (int i = 0; i < own.length(); i++) {
            if (own.charAt(i) == '"') {
                quoted = !quoted;
            } else if (own.charAt(i) == '#' && !TAG.matcher(own).region(i, own.length()).lookingAt()
                    && (!quoted || i + 1 == own.length() || own.charAt(i + 1) == ' ')) {
                return own.substring(0, i);
            }
        }
        return own;
    }

    private static List<String> words(String text) {
        List<String> words = new ArrayList<>();
        for (String word : BETWEEN_WORDS.split(text)) {
            // The player may have written iron_ingot: or iron_ingot:create:brass_ingot or iron_ingot:-1
            String[] parts = word.split(":");
            int nameParts = parts.length == 4 || parts.length == 3 && parts[2].equals("-1") ? 2 : 1;
            boolean twoNames = parts.length == 3 || parts.length == 4 || parts.length == 2 && parts[1].equals("-1");
            if (twoNames && !word.contains("&")) {
                words.add(String.join(":", List.of(parts).subList(0, nameParts)));
                words.add(String.join(":", List.of(parts).subList(nameParts, parts.length)));
            } else {
                words.add(String.join(":", parts));
            }
        }
        words.removeIf(word -> FILLER.matcher(word).matches());
        return List.copyOf(words);
    }
}
