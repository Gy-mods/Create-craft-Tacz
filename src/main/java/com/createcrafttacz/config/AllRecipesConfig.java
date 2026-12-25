package com.createcrafttacz.config;

import com.createcrafttacz.cost.BasinBatch;
import com.createcrafttacz.cost.Cost;
import com.createcrafttacz.cost.Craftable;
import com.createcrafttacz.cost.Material;
import com.createcrafttacz.cost.MaterialNames;
import com.createcrafttacz.cost.Part;
import com.createcrafttacz.tacz.InGameNames;
import com.createcrafttacz.tacz.TaczEntry;
import com.createcrafttacz.tacz.TaczKind;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.CRC32;

/**
 * The folder allrecipes. It has a file for every gun pack with all of its recipes, where the player can change them.
 * <p>
 * Recipes the player has not touched are written anew every time, because gun packs and materials.toml can change. A
 * checksum behind the name of each recipe tells them apart from the ones the player has changed.
 */
final class AllRecipesConfig {
    private static final String HEADER = """
            How to read a recipe:
              [gun.ak47]                                      this is what the AKM is made of:
              "38 iron_ingot" = "createnuclear:lead_ingot"    38 iron ingots, or lead ingots instead of them,
              "10 #minecraft:logs" = ""                       and 10 logs of any kind

            Change whatever you like: the numbers, the materials, the alternatives behind them, or whole lines.
            Then save the file and type /reload in the game, or load the world again.
              - To get the original recipe back, delete the recipe together with its name.
              - To switch a recipe off, delete only the lines below its name.
              - makes = 50 says how many items the recipe gives.
              - Ammo can have more than one recipe: [ammo.9mm], [ammo.9mm.2], [ammo.9mm.3] and so on.
              - The file materials.toml changes a material in all recipes at once, except in those you have changed here.

            Everything after a double # is written by the mod. Use a single # for your own notes.
            The code after the ~ shows the mod that you have not changed a recipe, so please leave it alone.""";
    private static final Map<TaczKind, String> SECTIONS = Map.of(
            TaczKind.GUN, "Guns", TaczKind.ATTACHMENT, "Attachments", TaczKind.AMMO, "Ammo",
            TaczKind.MELEE, "Melee weapons", TaczKind.THROWABLE, "Throwables", TaczKind.CONSUMABLE, "Consumables");

    private static final Pattern NAME = Pattern.compile("([a-z]+)[./](?:[a-z0-9_.-]+:)?(.+)");
    private static final Pattern NUMBERED = Pattern.compile("(.+)\\.(\\d{1,4})");
    private static final Pattern CHECKSUM = Pattern.compile("~([0-9a-f]{6})$");
    private static final Pattern COUNT = Pattern.compile("x?(\\d{1,5})x?", Pattern.CASE_INSENSITIVE);
    private static final int LARGEST_COUNT = 99999;
    /** The recipe pages of JEI do not have room for more. */
    private static final int MOST_MATERIALS = 12;
    /** Minecraft cannot save an item stack with more than this. */
    private static final int LARGEST_RESULT = 99;

    /** @param number 1 for the first recipe of an item. Only ammo can have more. */
    private record Name(TaczEntry entry, int number) {
        @Override
        public String toString() {
            return "[" + entry.kind().getSerializedName() + "." + ConfigFile.quoted(entry.id().getPath())
                    + (number == 1 ? "" : "." + number) + "]";
        }
    }

    /**
     * One recipe the way it is in the file.
     *
     * @param above the player's comments above the name
     * @param lines everything below the name, without empty lines
     */
    private record Block(List<ConfigLine> above, ConfigLine header, List<ConfigLine> lines) {
        /** Whether the player has left this as the mod wrote it. */
        boolean isUntouched(Name name) {
            Matcher checksum = CHECKSUM.matcher(header.note());
            return checksum.find() && checksum.group(1).equals(checksum(name, lines));
        }
    }

    private final String namespace;
    private final ConfigFile file;
    private final MaterialNames names;
    private final InGameNames inGameNames;

    private AllRecipesConfig(String namespace, ConfigFile file, MaterialNames names, InGameNames inGameNames) {
        this.namespace = namespace;
        this.file = file;
        this.names = names;
        this.inGameNames = inGameNames;
    }

    /** Reads the files, brings them up to date, and returns the recipes with the player's changes. */
    static List<Craftable> update(Path folder, List<Craftable> craftables, MaterialNames names, InGameNames inGameNames,
                                  ConfigProblems problems) {
        Map<String, List<Craftable>> byNamespace = craftables.stream().collect(Collectors.groupingBy(
                craftable -> craftable.entry().id().getNamespace(), TreeMap::new, Collectors.toList()));
        List<Craftable> result = new ArrayList<>();
        byNamespace.forEach((namespace, content) -> {
            ConfigFile file = new ConfigFile(folder, "allrecipes/" + namespace + ".toml", 0, problems);
            result.addAll(new AllRecipesConfig(namespace, file, names, inGameNames).update(content));
        });
        return result;
    }

    private List<Craftable> update(List<Craftable> craftables) {
        List<Block> blocks = split(file.read());
        Block beginning = blocks.removeFirst();
        Set<TaczEntry> entries = craftables.stream().map(Craftable::entry).collect(Collectors.toSet());
        Map<TaczEntry, Map<Integer, List<Block>>> written = new HashMap<>();
        List<Block> nameless = new ArrayList<>();
        for (Block block : blocks) {
            Name name = parseName(block.header.header(), entries);
            (name == null ? nameless : written.computeIfAbsent(name.entry, entry -> new TreeMap<>())
                    .computeIfAbsent(name.number, number -> new ArrayList<>())).add(block);
        }

        file.addNote("All recipes of " + inGameNames.gunPack(namespace));
        file.addNote("");
        HEADER.lines().forEach(file::addNote);
        if (!beginning.lines.isEmpty()) {
            file.addLine("");
        }
        beginning.lines.forEach(line -> write(line, line.isComment() ? null
                : "This belongs to no recipe. The name has to come first, for example [gun.ak47]."));
        nameless.forEach(block -> writeUseless(block, "This is not the name of a recipe. It has to look like [gun.ak47]."));

        List<Craftable> result = new ArrayList<>();
        TaczKind section = null;
        for (Craftable craftable : craftables) {
            if (craftable.entry().kind() != section) {
                section = craftable.entry().kind();
                writeSection(SECTIONS.get(section));
            }
            result.add(update(craftable, written.getOrDefault(craftable.entry(), new TreeMap<>())));
            written.remove(craftable.entry());
        }
        writeUnknown(written);
        file.save();
        return result;
    }

    /** Cuts the file into recipes. The first block is what comes before the first name. */
    private static List<Block> split(List<ConfigLine> lines) {
        List<Block> blocks = new ArrayList<>();
        blocks.add(new Block(List.of(), ConfigLine.parse(""), new ArrayList<>()));
        List<ConfigLine> comments = new ArrayList<>();
        for (ConfigLine line : lines) {
            if (line.isComment()) {
                comments.add(line);
            } else if (line.isHeader()) {
                blocks.add(new Block(List.copyOf(comments), line, new ArrayList<>()));
                comments.clear();
            } else {
                // Comments above an ingredient or an empty line are still about the same recipe
                blocks.getLast().lines.addAll(comments);
                comments.clear();
                if (!line.isBlank()) {
                    blocks.getLast().lines.add(line);
                }
            }
        }
        blocks.getLast().lines.addAll(comments);
        return blocks;
    }

    /** Understands {@code gun.ak47}, {@code gun."m4/short"}, {@code ammo.9mm.2} and {@code gun/tacz:ak47}. */
    @Nullable
    private Name parseName(String header, Set<TaczEntry> entries) {
        Matcher name = NAME.matcher(header.replaceAll("[\"'\\s]", "").toLowerCase(Locale.ROOT));
        TaczKind kind = !name.matches() ? null : Arrays.stream(TaczKind.values())
                .filter(candidate -> candidate.getSerializedName().equals(name.group(1))).findFirst().orElse(null);
        ResourceLocation id = kind == null ? null : ResourceLocation.tryBuild(namespace, name.group(2));
        if (id == null) {
            return null;
        }
        TaczEntry entry = new TaczEntry(kind, id);
        Matcher numbered = NUMBERED.matcher(id.getPath());
        return entries.contains(entry) || !numbered.matches() ? new Name(entry, 1)
                : new Name(new TaczEntry(kind, id.withPath(numbered.group(1))), Integer.parseInt(numbered.group(2)));
    }

    // ------------------------------------------------------------------------------------------------- the recipes

    /**
     * Writes the recipes of one item, and returns what the player wants them to be.
     *
     * @param written what the file says about this item, by the number of the recipe
     */
    private Craftable update(Craftable craftable, Map<Integer, List<Block>> written) {
        for (int number = 1; number <= craftable.recipes().size(); number++) {
            written.putIfAbsent(number, List.of());
        }
        List<Cost> recipes = new ArrayList<>();
        boolean anyChanged = false;
        for (Map.Entry<Integer, List<Block>> recipe : written.entrySet()) {
            int number = recipe.getKey();
            Name name = new Name(craftable.entry(), number);
            Cost original = number >= 1 && number <= craftable.recipes().size() ? craftable.recipes().get(number - 1) : null;
            String originalContent = original == null ? null : content(originalLines(original, craftable));
            List<Block> changed = recipe.getValue().stream()
                    .filter(block -> !block.isUntouched(name) && !content(block.lines).equals(originalContent)).toList();
            Cost result = original;
            if (changed.isEmpty()) {
                if (original != null) {
                    writeOriginal(name, craftable, original, recipe.getValue().isEmpty() ? null : recipe.getValue().getFirst());
                }
            } else if (number != 1 && !craftable.entry().kind().isMixed()) {
                changed.forEach(block -> writeUseless(block, "Only ammo can have more than one recipe."));
            } else {
                result = writeChanged(name, craftable, original, changed.getFirst());
                anyChanged = true;
                changed.stream().skip(1).forEach(block -> writeUseless(block, "There is already a recipe with this name."));
            }
            if (result != null) {
                recipes.add(result);
            }
        }
        return anyChanged ? craftable.with(recipes, Craftable.Origin.CONFIG) : craftable;
    }

    /** @param old what the file says about it now, or null if it is new */
    private void writeOriginal(Name name, Craftable craftable, Cost original, @Nullable Block old) {
        List<ConfigLine> lines = originalLines(original, craftable);
        if (old != null) {
            lines = content(old.lines).equals(content(lines)) ? old.lines // with the player's formatting and comments
                    : Stream.concat(old.lines.stream().filter(ConfigLine::isComment), lines.stream()).toList();
        }
        String origin = switch (craftable.origin()) {
            case STANDARD_COST -> "standard cost because the gun pack has no recipe";
            case DATA_PACK -> "from a data pack";
            default -> "";
        };
        String checksum = "~" + checksum(name, lines);
        writeName(old == null ? List.of() : old.above);
        file.addLine(old == null ? name.toString() : old.header.own(), (note(craftable, origin) + " " + checksum).strip());
        lines.forEach(line -> write(line, null));
    }

    /**
     * Writes a recipe the player has changed.
     *
     * @return the recipe to use, or null for none
     */
    @Nullable
    private Cost writeChanged(Name name, Craftable craftable, @Nullable Cost original, Block block) {
        Map<ConfigLine, String> problems = new HashMap<>();
        boolean isSwitchedOff = block.lines.stream().allMatch(line -> line.isComment() || isMakes(line));
        Cost changed = isSwitchedOff ? null : readCost(craftable, original, block, problems);
        String state;
        if (isSwitchedOff) {
            state = "switched off";
        } else if (changed == null) {
            state = original == null ? "not used because of a PROBLEM" : "the original recipe is used because of a PROBLEM";
        } else {
            state = original == null ? "your own recipe" : "changed";
            if (craftable.entry().kind().isMixed()) {
                Cost wanted = changed;
                changed = BasinBatch.fit(wanted, craftable.result().getMaxStackSize());
                if (changed.makes() < wanted.makes()) {
                    state += ", too large for a basin, so it makes " + changed.makes() + " at a time";
                } else if (!changed.equals(wanted)) {
                    problems.put(block.header, "A basin only has room for one stack of each material, so it needs less than this.");
                }
            }
        }

        writeName(block.above);
        if (problems.containsKey(block.header)) {
            file.addProblem(block.header.own(), problems.get(block.header));
        } else {
            file.addLine(block.header.own(), note(craftable, state));
        }
        if (original != null) {
            file.addNote("Original: " + describe(original));
        }
        block.lines.forEach(line -> write(line, problems.get(line)));
        return isSwitchedOff || changed != null ? changed : original;
    }

    /** Recipes of items that do not exist. The gun pack may have been changed, or there is a typo in the name. */
    private void writeUnknown(Map<TaczEntry, Map<Integer, List<Block>>> unknown) {
        Map<String, Runnable> recipes = new TreeMap<>();
        unknown.forEach((entry, numbers) -> numbers.forEach((number, blocks) -> {
            Name name = new Name(entry, number);
            List<Block> changed = blocks.stream().filter(block -> !block.isUntouched(name)).toList();
            if (!changed.isEmpty()) {
                recipes.put(name.toString(), () -> changed.forEach(block -> {
                    // Without a note, the player has only just written this
                    String problem = block.header.note().isEmpty() || block.header.note().startsWith(ConfigFile.PROBLEM)
                            ? names.find(entry.toString()).mapOrElse(hidden -> "The gun pack hides this, so nobody can make it.",
                            error -> error.message()) : null;
                    if (problem != null) {
                        writeUseless(block, problem);
                    } else {
                        writeName(block.above);
                        file.addLine(block.header.own(), "not in the gun pack at the moment");
                        block.lines.forEach(line -> write(line, null));
                    }
                }));
            }
        }));
        if (!recipes.isEmpty()) {
            writeSection("Not in this gun pack");
            recipes.values().forEach(Runnable::run);
        }
    }

    // ------------------------------------------------------------------------------------------------- reading a recipe

    /** @return null when there is a mistake, which is then added to the problems */
    @Nullable
    private Cost readCost(Craftable craftable, @Nullable Cost original, Block block, Map<ConfigLine, String> problems) {
        List<Part> parts = new ArrayList<>();
        int makes = original == null ? 1 : original.makes();
        boolean isCorrect = true;
        for (ConfigLine line : block.lines) {
            if (line.isComment()) {
                continue;
            }
            if (isMakes(line)) {
                int limit = craftable.entry().kind().isMixed() ? LARGEST_COUNT : LARGEST_RESULT;
                makes = line.words().size() == 2 ? count(line.words().getLast()) : 0;
                if (makes < 1 || makes > limit) {
                    problems.put(line, "This needs a number from 1 to " + limit + ".");
                    isCorrect = false;
                }
                continue;
            }
            Part part = readPart(line, problems);
            if (part == null) {
                isCorrect = false;
            } else if (part.count() > 0 && !part.materials().isEmpty()) {
                parts.add(part);
            }
        }
        if (isCorrect && parts.isEmpty()) {
            problems.put(block.header, "A recipe needs at least one material.");
        } else if (craftable.entry().kind().isMixed() && parts.size() > BasinBatch.SLOTS) {
            problems.put(block.header, "A basin only has room for " + BasinBatch.SLOTS + " different materials.");
        } else if (parts.size() > MOST_MATERIALS) {
            problems.put(block.header, "A recipe can have " + MOST_MATERIALS + " different materials at most.");
        } else if (isCorrect) {
            return Cost.of(parts, makes);
        }
        return null;
    }

    /**
     * Reads a line like {@code "38 iron_ingot" = "createnuclear:lead_ingot"}.
     *
     * @return null when there is a mistake, which is then added to the problems
     */
    @Nullable
    private Part readPart(ConfigLine line, Map<ConfigLine, String> problems) {
        List<String> words = new ArrayList<>(line.words());
        String count = words.stream().filter(word -> count(word) >= 0).findFirst().orElse(null);
        words.remove(count);
        if (count == null || words.isEmpty()) {
            problems.put(line, "This needs a number and a material, for example \"5 iron_ingot\".");
            return null;
        }
        return names.find(words.getFirst()).mapOrElse(material -> {
            Alternatives alternatives = Alternatives.read(material.name(), words.subList(1, words.size()), names);
            if (!alternatives.problems().isEmpty()) {
                problems.put(line, String.join(" ", alternatives.problems()));
            }
            return new Part(count(count), alternatives.accepted(material));
        }, error -> {
            problems.put(line, error.message());
            return null;
        });
    }

    private static boolean isMakes(ConfigLine line) {
        return !line.words().isEmpty() && line.words().getFirst().equalsIgnoreCase("makes");
    }

    /** Understands 38, 38x and x38. Returns -1 for everything else. */
    private static int count(String word) {
        Matcher count = COUNT.matcher(word);
        return count.matches() ? Integer.parseInt(count.group(1)) : -1;
    }

    // ------------------------------------------------------------------------------------------------- writing

    private static List<ConfigLine> originalLines(Cost cost, Craftable craftable) {
        List<String> lines = new ArrayList<>();
        if (cost.makes() != 1 || craftable.entry().kind().isMixed()) {
            lines.add("makes = " + cost.makes());
        }
        for (Part part : cost.parts()) {
            String others = part.materials().stream().skip(1).map(Material::name).collect(Collectors.joining(", "));
            lines.add("\"" + part.count() + " " + part.materials().getFirst() + "\" = \"" + others + "\"");
        }
        return lines.stream().map(ConfigLine::parse).toList();
    }

    private static String describe(Cost cost) {
        return cost.parts().stream().map(part -> part.count() + " " + part.materials().stream().map(Material::name)
                .collect(Collectors.joining(" or "))).collect(Collectors.joining(", "))
                + (cost.makes() == 1 ? "" : ", makes " + cost.makes());
    }

    /** The name of the item in the game, and something about the recipe. */
    private String note(Craftable craftable, String state) {
        return Stream.of(inGameNames.of(craftable.entry()).orElse(""), state)
                .filter(text -> !text.isEmpty()).collect(Collectors.joining(", "));
    }

    /** What the lines say, however the player has formatted or sorted them. */
    private static String content(List<ConfigLine> lines) {
        return lines.stream().filter(line -> !line.isComment())
                .map(line -> line.words().stream().map(MaterialNames::normalize).collect(Collectors.joining(" ")))
                .sorted().collect(Collectors.joining("\n"));
    }

    private static String checksum(Name name, List<ConfigLine> lines) {
        CRC32 checksum = new CRC32();
        checksum.update((name + "\n" + content(lines)).getBytes(StandardCharsets.UTF_8));
        return String.format("%06x", checksum.getValue() & 0xFFFFFF);
    }

    private void writeSection(String title) {
        file.addLine("");
        file.addNote("--------------------------------------------- " + title);
    }

    /** Begins a new recipe. */
    private void writeName(List<ConfigLine> above) {
        file.addLine("");
        above.forEach(line -> write(line, null));
    }

    private void writeUseless(Block block, String problem) {
        writeName(block.above);
        write(block.header, problem);
        block.lines.forEach(line -> write(line, null));
    }

    private void write(ConfigLine line, @Nullable String problem) {
        if (problem == null) {
            file.addLine(line.own());
        } else {
            file.addProblem(line.own(), problem);
        }
    }
}
