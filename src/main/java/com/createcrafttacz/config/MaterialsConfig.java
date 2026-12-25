package com.createcrafttacz.config;

import com.createcrafttacz.cost.Cost;
import com.createcrafttacz.cost.Craftable;
import com.createcrafttacz.cost.Material;
import com.createcrafttacz.cost.MaterialNames;
import com.createcrafttacz.cost.Part;
import com.createcrafttacz.tacz.InGameNames;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The file materials.toml. It has a line for every material in the recipes, where the player can add other items that do
 * the same job, or replace the material with them.
 */
final class MaterialsConfig {
    private static final String HEADER = """
            What guns, attachments and ammo are made of, with the most used materials first.

            Write other items between the quotes and they can be used too:
              iron_ingot = "create:zinc_ingot, create:brass_ingot"
            With -1 the material itself is no longer accepted, only the other items:
              iron_ingot = "create:brass_ingot, -1"
            With only a -1 the material is no longer needed (recipes that need nothing else keep it):
              iron_ingot = "-1"
            Item tags like #c:ingots/lead and things from gun packs like ammo/tacz:9mm work as well.

            Save the file and type /reload in the game, or load the world again. The notes in this file will then say what
            the recipes accept, or what is wrong. To change only one recipe, look in the folder allrecipes.

            Everything after a double # is written by the mod. Use a single # for your own notes.
            If you delete a line, it comes back with its original setting.""";

    /** A line for a material, with the player's comments above it. */
    private record Line(List<String> comments, ConfigLine text) {
        List<String> others() {
            return text.words().subList(1, text.words().size());
        }
    }

    private final ConfigFile file;
    private final MaterialNames names;
    private final InGameNames inGameNames;

    private MaterialsConfig(ConfigFile file, MaterialNames names, InGameNames inGameNames) {
        this.file = file;
        this.names = names;
        this.inGameNames = inGameNames;
    }

    /** Reads the file, brings it up to date, and returns the recipes with the materials the player wants. */
    static List<Craftable> update(Path folder, List<Craftable> craftables, MaterialNames names, InGameNames inGameNames,
                                  ConfigProblems problems) {
        MaterialsConfig config = new MaterialsConfig(new ConfigFile(folder, "materials.toml", 48, problems), names, inGameNames);
        // Data packs decide themselves what their recipes need
        List<Craftable> affected = craftables.stream().filter(craftable -> craftable.origin() != Craftable.Origin.DATA_PACK).toList();
        Map<Material, List<Material>> accepted = config.update(affected.stream().flatMap(craftable -> craftable.recipes().stream())
                .flatMap(cost -> cost.parts().stream().flatMap(part -> part.materials().stream()).distinct())
                .collect(Collectors.groupingBy(material -> material, Collectors.counting())));
        return craftables.stream().map(craftable -> craftable.origin() == Craftable.Origin.DATA_PACK ? craftable
                : craftable.with(craftable.recipes().stream().map(cost -> replace(cost, accepted)).toList(), craftable.origin())).toList();
    }

    private static Cost replace(Cost cost, Map<Material, List<Material>> accepted) {
        List<Part> parts = cost.parts().stream()
                .map(part -> new Part(part.count(), part.materials().stream()
                        .flatMap(material -> accepted.get(material).stream()).distinct().toList()))
                .filter(part -> !part.materials().isEmpty()).toList();
        return parts.isEmpty() ? cost : Cost.of(parts, cost.makes());
    }

    /**
     * @param uses how many recipes need each material
     * @return what can be used for each material
     */
    private Map<Material, List<Material>> update(Map<Material, Long> uses) {
        Map<String, List<Line>> lines = new TreeMap<>();
        List<Line> withoutName = new ArrayList<>();
        List<String> comments = new ArrayList<>();
        for (ConfigLine text : file.read()) {
            if (text.isComment()) {
                comments.add(text.own());
            } else if (!text.isBlank()) {
                Line line = new Line(List.copyOf(comments), text);
                comments.clear();
                if (text.isHeader() || text.words().isEmpty()) {
                    withoutName.add(line);
                } else {
                    String name = text.words().getFirst();
                    lines.computeIfAbsent(names.find(name).mapOrElse(Material::name, error -> MaterialNames.normalize(name)),
                            key -> new ArrayList<>()).add(line);
                }
            }
        }

        HEADER.lines().forEach(file::addNote);
        file.addLine("");
        for (Line line : withoutName) {
            line.comments.forEach(file::addLine);
            file.addProblem(line.text.own(), "There is no material in this line.");
        }
        Map<Material, List<Material>> accepted = new HashMap<>();
        List<Material> items = uses.keySet().stream().filter(material -> !material.isTacz())
                .sorted(Comparator.<Material, Long>comparing(uses::get).reversed().thenComparing(Material::name)).toList();
        for (Material material : items) {
            accepted.put(material, update(material, uses.get(material), lines.remove(material.name())));
        }
        List<Material> taczItems = uses.keySet().stream().filter(Material::isTacz).sorted(Comparator.comparing(Material::name)).toList();
        if (!taczItems.isEmpty()) {
            file.addLine("");
            file.addNote("Guns, attachments and ammo that are needed to make other things");
            for (Material material : taczItems) {
                accepted.put(material, update(material, uses.get(material), lines.remove(material.name())));
            }
        }
        lines.forEach((name, unused) -> unused.removeIf(line -> line.comments.isEmpty()
                && String.join(" ", line.others()).equals(Alternatives.builtIn(name))));
        addUnused(lines.values().stream().flatMap(Collection::stream).toList());
        comments.forEach(file::addLine);
        file.save();
        return accepted;
    }

    /** Writes the lines of one material, and returns what can be used for it. */
    private List<Material> update(Material material, long uses, List<Line> written) {
        List<Line> lines = written != null ? written : List.of(new Line(List.of(),
                ConfigLine.parse(ConfigFile.quoted(material.name()) + " = \"" + Alternatives.builtIn(material.name()) + '"')));
        Alternatives all = Alternatives.read(material.name(), lines.stream().flatMap(line -> line.others().stream()).toList(), names);
        List<Material> accepted = all.accepted(material);

        String note = accepted.stream().map(other -> other.displayName(inGameNames)).distinct().collect(Collectors.joining(" or "));
        if (accepted.isEmpty()) {
            note = "not needed any more";
        } else if (!accepted.contains(material)) {
            note = "only " + note;
        }
        note += uses == 1 ? " - 1 recipe" : " - " + uses + " recipes";
        if (!all.missingMods().isEmpty()) {
            note += " (" + String.join(", ", all.missingMods()) + " is not installed)";
        }
        for (Line line : lines) {
            line.comments.forEach(file::addLine);
            List<String> problems = Alternatives.read(material.name(), line.others(), names).problems();
            if (problems.isEmpty()) {
                file.addLine(line.text.own(), note);
            } else {
                file.addProblem(line.text.own(), String.join(" ", problems));
            }
        }
        return accepted;
    }

    /** Settings for materials that no recipe has. They may belong to a gun pack that comes back later, or have a typo. */
    private void addUnused(List<Line> lines) {
        if (!lines.isEmpty()) {
            file.addLine("");
        }
        for (Line line : lines) {
            line.comments.forEach(file::addLine);
            String name = line.text.words().getFirst();
            names.find(name).ifSuccess(material -> file.addLine(line.text.own(), "no recipe needs this at the moment")).ifError(error -> {
                if (MaterialNames.isFromMissingMod(MaterialNames.normalize(name))) {
                    file.addLine(line.text.own(), "no recipe needs this at the moment");
                } else {
                    file.addProblem(line.text.own(), error.message());
                }
            });
        }
    }
}
