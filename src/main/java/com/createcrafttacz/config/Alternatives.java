package com.createcrafttacz.config;

import com.createcrafttacz.cost.Material;
import com.createcrafttacz.cost.MaterialNames;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static java.util.Map.entry;

/**
 * What a line in one of the config files says behind the material: other items that can be used too, and perhaps a -1,
 * which means that the material itself is not wanted.
 *
 * @param problems    one text for every name that does not exist
 * @param missingMods the mods that alternatives from {@link #BUILT_IN} would need
 */
record Alternatives(List<Material> others, boolean withoutOriginal, List<String> problems, List<String> missingMods) {
    /** The metals and minerals of Create, Create Nuclear and Create Propulsion that stand in for the vanilla ones */
    private static final Map<String, String> BUILT_IN = Map.ofEntries(
            entry("copper_ingot", "create:zinc_ingot"),
            entry("copper_block", "create:zinc_block"),
            entry("gold_ingot", "create:brass_ingot"),
            entry("gold_nugget", "create:brass_nugget"),
            entry("gold_block", "create:brass_block"),
            entry("iron_ingot", "createnuclear:lead_ingot"),
            entry("iron_nugget", "createnuclear:lead_nugget"),
            entry("iron_block", "createnuclear:lead_block"),
            entry("diamond", "createpropulsion:platinum_ingot"),
            entry("diamond_block", "createpropulsion:platinum_block"),
            entry("lapis_lazuli", "createnuclear:thorium_dust"),
            entry("quartz", "createnuclear:nitrate"),
            entry("blaze_rod", "createnuclear:uranium_powder"));

    /** What a new line for this material says. */
    static String builtIn(String material) {
        return BUILT_IN.getOrDefault(material, "");
    }

    static Alternatives read(String material, List<String> words, MaterialNames names) {
        Alternatives result = new Alternatives(new ArrayList<>(), words.contains("-1"), new ArrayList<>(), new ArrayList<>());
        for (String word : words) {
            if (word.equals("-1")) {
                continue;
            }
            names.find(word).ifSuccess(result.others::add).ifError(error -> {
                if (MaterialNames.normalize(word).equals(builtIn(material)) && MaterialNames.isFromMissingMod(word)) {
                    result.missingMods.add(word.substring(0, word.indexOf(':')));
                } else {
                    result.problems.add(error.message());
                }
            });
        }
        return result;
    }

    /** Everything that can be used in the end. If none of the other items exist, a -1 does not count. */
    List<Material> accepted(Material original) {
        boolean keepOriginal = !withoutOriginal || others.isEmpty() && !(problems.isEmpty() && missingMods.isEmpty());
        return Stream.concat(keepOriginal ? Stream.of(original) : Stream.empty(), others.stream()).distinct().toList();
    }
}
