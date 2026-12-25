package com.createcrafttacz.gametest;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.config.ConfigProblems;
import com.createcrafttacz.config.RecipeConfig;
import com.createcrafttacz.cost.Cost;
import com.createcrafttacz.cost.Craftable;
import com.createcrafttacz.cost.MaterialNames;
import com.createcrafttacz.cost.Part;
import com.createcrafttacz.recipe.AmmoMixingRecipe;
import com.createcrafttacz.recipe.GunsmithAssemblyRecipe;
import com.createcrafttacz.recipe.RecipeGenerator;
import com.createcrafttacz.tacz.InGameNames;
import com.createcrafttacz.tacz.TaczCatalog;
import com.createcrafttacz.tacz.TaczEntry;
import com.simibubi.create.AllItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The config files of the player. Every test has a folder of its own, away from the config of the game. */
@GameTestHolder(CreateCraftTacz.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ConfigTests {
    private static final TaczEntry AK47 = Machines.gun("tacz:ak47");
    private static final TaczEntry AMMO = Machines.ammo("tacz:9mm");
    private static final String MATERIALS = "materials.toml";
    private static final String RECIPES = "allrecipes/tacz.toml";
    /** What the recipes accept instead of iron. The other alternatives in these tests come from Create itself. */
    private static final String LEAD = ModList.get().isLoaded("createnuclear") ? "createnuclear:lead_ingot" : "";

    private ConfigTests() {
    }

    @FunctionalInterface
    private interface Test {
        void run(Config config) throws IOException;
    }

    /** Runs a test with an empty config folder. */
    private static void test(GameTestHelper helper, Test test) {
        try {
            Path folder = Files.createTempDirectory("create_craft_tacz");
            try {
                test.run(new Config(helper, folder));
            } finally {
                FileUtils.deleteDirectory(folder.toFile());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        helper.succeed();
    }

    /** Plays the part of the game, which loads the recipes, and that of the player, who edits the files. */
    private static final class Config {
        private final GameTestHelper helper;
        private final Path folder;
        private final MaterialNames names;
        private final InGameNames inGameNames;
        private List<Craftable> originals;
        private Map<TaczEntry, Craftable> loaded = Map.of();
        private List<String> problems = List.of();

        Config(GameTestHelper helper, Path folder) {
            this.helper = helper;
            this.folder = folder;
            this.names = new MaterialNames(helper.getLevel().registryAccess());
            this.inGameNames = new InGameNames(helper.getLevel().getServer().getResourceManager());
            this.originals = List.of(
                    craftable(AK47, cost(1, sized(38, Ingredient.of(Tags.Items.INGOTS_IRON)),
                            sized(6, Ingredient.of(Items.GOLD_INGOT)), sized(10, Ingredient.of(ItemTags.LOGS)))),
                    craftable(AMMO, cost(50, sized(10, Ingredient.of(Tags.Items.INGOTS_COPPER)),
                            sized(2, Ingredient.of(Tags.Items.GUNPOWDERS)))));
        }

        Craftable craftable(TaczEntry entry, Cost... recipes) {
            return new Craftable(entry, entry.createStack(helper.getLevel().registryAccess()), List.of(recipes), Craftable.Origin.GUN_PACK);
        }

        Cost cost(int makes, SizedIngredient... ingredients) {
            return names.cost(List.of(ingredients), makes);
        }

        void load() {
            ConfigProblems found = new ConfigProblems();
            loaded = RecipeConfig.apply(folder, originals, names, inGameNames, found).stream()
                    .collect(Collectors.toMap(Craftable::entry, craftable -> craftable));
            problems = found.messages();
        }

        String read(String file) throws IOException {
            return Files.readString(folder.resolve(file)).replace("\r\n", "\n");
        }

        void write(String file, String text) throws IOException {
            Files.createDirectories(folder.resolve(file).getParent());
            Files.writeString(folder.resolve(file), text);
        }

        void replace(String file, String old, String replacement) throws IOException {
            String text = read(file);
            assertPartOf(file, text, old);
            write(file, text.replace(old, replacement));
        }

        void assertContains(String file, String... texts) throws IOException {
            // The space between the columns does not matter
            String content = read(file).replaceAll(" +", " ");
            content = content.replaceAll("~[0-9a-f]{6}", "~code");
            for (String text : texts) {
                assertPartOf(file, content, text);
            }
        }

        /** Loading the files again must not change them. */
        void assertStays(String file, String text) throws IOException {
            assertPartOf(file, read(file) + "<end>", text + "<end>");
        }

        private void assertPartOf(String file, String content, String text) {
            if (!content.contains(text)) {
                // Minecraft puts the message of a failed test in a book, and crashes if it does not fit
                CreateCraftTacz.LOGGER.error("{} does not contain {}:\n{}", file, text, content);
                helper.fail(file + " has to contain " + StringUtils.abbreviate(text, 200));
            }
        }

        void assertProblems(String... parts) {
            helper.assertTrue(problems.size() == parts.length, "Expected " + parts.length + " problems, found " + problems);
            for (int i = 0; i < parts.length; i++) {
                helper.assertTrue(problems.get(i).contains(parts[i]), "Expected the problem " + parts[i] + ", found " + problems);
            }
        }

        /** Checks how many of an item the first recipe needs if somebody only uses this item. */
        void assertNeeds(TaczEntry entry, int count, Item item) {
            assertNeeds(loaded.get(entry).recipes().getFirst(), count, item);
        }

        void assertNeeds(Cost cost, int count, Item item) {
            helper.assertValueEqual(cost.parts().stream().filter(part -> part.ingredient().test(new ItemStack(item)))
                    .mapToInt(Part::count).sum(), count, item.toString());
        }

        void assertUnchanged(TaczEntry entry) {
            Craftable original = originals.stream().filter(craftable -> craftable.entry().equals(entry)).findFirst().orElseThrow();
            helper.assertValueEqual(loaded.get(entry).recipes().size(), original.recipes().size(), "recipes of " + entry);
            helper.assertValueEqual(loaded.get(entry).recipes().getFirst().parts().stream().map(Part::count).toList(),
                    original.recipes().getFirst().parts().stream().map(Part::count).toList(), "cost of " + entry);
        }
    }

    private static SizedIngredient sized(int count, Ingredient ingredient) {
        return new SizedIngredient(ingredient, count);
    }

    // ------------------------------------------------------------------------------------------------- materials.toml

    @GameTest(template = "empty")
    public static void materialsFileListsEveryMaterial(GameTestHelper helper) {
        test(helper, config -> {
            config.load();
            config.assertProblems();
            config.assertContains(MATERIALS,
                    "\niron_ingot = \"createnuclear:lead_ingot\" ## Iron Ingot"
                            + (LEAD.isEmpty() ? " - 1 recipe (createnuclear is not installed)\n" : " or Lead Ingot - 1 recipe\n"),
                    "\ngold_ingot = \"create:brass_ingot\" ## Gold Ingot or Brass Ingot - 1 recipe\n",
                    "\ncopper_ingot = \"create:zinc_ingot\" ## Copper Ingot or Zinc Ingot - 1 recipe\n",
                    "\ngunpowder = \"\" ## Gunpowder - 1 recipe\n",
                    "\n\"#minecraft:logs\" = \"\" ## Dark Oak Log and ");
            config.assertNeeds(AK47, 6, Items.GOLD_INGOT);
            config.assertNeeds(AK47, 6, AllItems.BRASS_INGOT.get());
            config.assertNeeds(AMMO, 10, Items.COPPER_INGOT);
            config.assertNeeds(AMMO, 10, AllItems.ZINC_INGOT.get());
        });
    }

    /** Nobody should have to know TOML to add an item. All of these mean the same. */
    @GameTest(template = "empty")
    public static void materialsCanBeReplaced(GameTestHelper helper) {
        List<String> spellings = List.of(
                "iron_ingot = \"create:brass_ingot, create:zinc_ingot, -1\"",
                "iron_ingot: create:brass_ingot, create:zinc_ingot, -1",
                "iron_ingot:create:brass_ingot,create:zinc_ingot,-1",
                "iron_ingot:-1 create:brass_ingot create:zinc_ingot",
                "  \"minecraft:iron_ingot\": [\"create:brass_ingot\", \"create:zinc_ingot\", \"-1\"],",
                "Iron_Ingot = create:brass_ingot or create:zinc_ingot or -1 # I like brass",
                "iron_ingot = \"create:brass_ingot, create:zinc_ingot, -1",
                "'iron_ingot' = '#c:ingots/brass; #c:ingots/zinc; -1'",
                "iron_ingot = #c:ingots/brass #c:ingots/zinc -1 # tags without quotes",
                "\"#c:ingots/iron\" = \"create:brass_ingot, create:zinc_ingot, -1\"",
                "iron_ingot = \"create:brass_ingot\"\n\n\niron_ingot = \"create:zinc_ingot, -1\"");
        test(helper, config -> {
            for (String spelling : spellings) {
                config.write(MATERIALS, spelling);
                config.load();
                config.assertProblems();
                config.assertNeeds(AK47, 0, Items.IRON_INGOT);
                config.assertNeeds(AK47, 38, AllItems.ZINC_INGOT.get());
                config.assertNeeds(AK47, 38 + 6, AllItems.BRASS_INGOT.get()); // It also stands in for gold
                config.assertContains(MATERIALS, " ## only Brass Ingot or Zinc Ingot - 1 recipe\n");
                for (String line : spelling.split("\n+")) {
                    helper.assertTrue(config.read(MATERIALS).contains(line), "the player's line is still there: " + line);
                }
            }
        });
    }

    @GameTest(template = "empty")
    public static void materialsCanBeAddedAndRemoved(GameTestHelper helper) {
        test(helper, config -> {
            config.write(MATERIALS, """
                    iron_ingot = "netherite_ingot"
                    gold_ingot = ""
                    "#minecraft:logs" = "-1"
                    copper_ingot = "-1"
                    gunpowder = "-1"
                    """);
            config.load();
            config.assertProblems();
            config.assertNeeds(AK47, 38, Items.IRON_INGOT);
            config.assertNeeds(AK47, 38, Items.NETHERITE_INGOT);
            config.assertNeeds(AK47, 0, AllItems.BRASS_INGOT.get());
            config.assertNeeds(AK47, 0, Items.OAK_LOG);
            config.assertContains(MATERIALS, "\"#minecraft:logs\" = \"-1\" ## not needed any more - 1 recipe\n");
            // Without copper and gunpowder there would be nothing left, and nothing is free
            config.assertNeeds(AMMO, 10, Items.COPPER_INGOT);
            config.assertNeeds(AMMO, 2, Items.GUNPOWDER);
        });
    }

    @GameTest(template = "empty")
    public static void mistakesInMaterialsAreExplained(GameTestHelper helper) {
        test(helper, config -> {
            config.write(MATERIALS, """
                    iron_ingot = "create:bras_ingot, -1"
                    gold_ingot = "mythril_ingot, create:zinc_ingot"
                    iorn_ingot = "create:zinc_ingot"
                    "someothermod:mythril" = "create:zinc_ingot"
                    gunpowder = "someothermod:powder"
                    """);
            config.load();
            config.assertProblems("There is no item mythril_ingot.", "There is no mod someothermod for someothermod:powder.",
                    "There is no item create:bras_ingot. Did you mean create:brass_ingot?",
                    "There is no item iorn_ingot. Did you mean iron_ingot?");
            for (String problem : config.problems) {
                int line = Integer.parseInt(problem.replaceAll("materials\\.toml, line (\\d+): .*", "$1"));
                helper.assertTrue(config.read(MATERIALS).split("\n")[line - 1].contains("## PROBLEM: " + problem.split(": ", 2)[1]),
                        "line " + line + " has the problem");
            }
            config.assertNeeds(AK47, 38, Items.IRON_INGOT); // -1 would have left nothing
            config.assertNeeds(AK47, 6, Items.GOLD_INGOT);
            config.assertNeeds(AK47, 6, AllItems.ZINC_INGOT.get());

            config.replace(MATERIALS, "create:bras_ingot", "create:brass_ingot");
            config.load();
            config.assertProblems("mythril_ingot", "someothermod:powder", "iorn_ingot");
            config.assertContains(MATERIALS, "\niron_ingot = \"create:brass_ingot, -1\" ## only Brass Ingot - 1 recipe\n");
            config.assertNeeds(AK47, 0, Items.IRON_INGOT);
        });
    }

    /** Comments survive, and settings do too when their gun pack is gone for a while. */
    @GameTest(template = "empty")
    public static void playersLinesStay(GameTestHelper helper) {
        test(helper, config -> {
            config.load();
            config.replace(MATERIALS, "copper_ingot = \"create:zinc_ingot\"", "# cheap ammo ÁŐű\ncopper_ingot   =   \"create:brass_ingot\"  # and brass");
            config.replace(MATERIALS, "gunpowder = \"\"", "gunpowder = \"\"\n# the end");
            List<Craftable> all = config.originals;
            config.originals = all.subList(0, 1);
            config.load();
            config.assertProblems();
            config.assertContains(MATERIALS, "\n# cheap ammo ÁŐű\ncopper_ingot = \"create:brass_ingot\" # and brass ## no recipe needs this at the moment\n", "\n# the end\n");
            helper.assertFalse(config.read(MATERIALS).contains("gunpowder = \"\""), "a line without a setting is not kept");
            config.originals = all;
            config.load();
            config.assertContains(MATERIALS, "\n# cheap ammo ÁŐű\ncopper_ingot = \"create:brass_ingot\" # and brass ## Copper Ingot or Brass Ingot - 1 recipe\n",
                    "\ngunpowder = \"\" ## Gunpowder - 1 recipe\n", "\n# the end\n");

            // Saved by an old editor that does not know UTF-8
            Files.write(config.folder.resolve(MATERIALS), "# Ágyú\niron_ingot = \"-1\"".getBytes(Charset.forName("windows-1250")));
            config.load();
            config.assertContains(MATERIALS, "\n# Ágyú\niron_ingot = \"-1\" ## not needed any more");
        });
    }

    /** Whatever is wrong with a file, the game has to start and the file must not be lost. */
    @GameTest(template = "empty")
    public static void unreadableFilesAreLeftAlone(GameTestHelper helper) {
        test(helper, config -> {
            Files.createDirectories(config.folder.resolve(MATERIALS).resolve("in the way"));
            config.write(RECIPES, "%$§\0\n]]\n[\n= = =\n\"\n:\n[gun.]\n[gun.ak47\n\"38 iron_ingot\n[gun.ak47]]\n-1 -1 -1\n");
            config.load();
            helper.assertTrue(config.problems.getFirst().startsWith("materials.toml: cannot be read"), config.problems.toString());
            helper.assertTrue(Files.isDirectory(config.folder.resolve(MATERIALS).resolve("in the way")), "not deleted");
            config.assertUnchanged(AMMO);
            config.assertNeeds(AK47, 38, Items.IRON_INGOT);
            config.assertContains(RECIPES, "%$§", "= = =", "-1 -1 -1");
            String once = config.read(RECIPES);
            config.load();
            config.assertStays(RECIPES, once);
        });
    }

    // ------------------------------------------------------------------------------------------------- allrecipes

    @GameTest(template = "empty")
    public static void recipeFilesListEveryRecipe(GameTestHelper helper) {
        test(helper, config -> {
            config.load();
            config.assertProblems();
            config.assertContains(RECIPES, "## All recipes of TAC Zero Default Pack\n", """
                    ## --------------------------------------------- Guns

                    [gun.ak47] ## AKM ~code
                    "38 iron_ingot" = "%s"
                    "6 gold_ingot" = "create:brass_ingot"
                    "10 #minecraft:logs" = ""

                    ## --------------------------------------------- Ammo

                    [ammo.9mm] ## 9mm Bullet ~code
                    makes = 50
                    "10 copper_ingot" = "create:zinc_ingot"
                    "2 gunpowder" = ""
                    """.formatted(LEAD));
            String file = config.read(RECIPES);
            String materials = config.read(MATERIALS);
            config.load();
            config.assertStays(RECIPES, file);
            config.assertStays(MATERIALS, materials);
        });
    }

    @GameTest(template = "empty")
    public static void recipesCanBeChanged(GameTestHelper helper) {
        test(helper, config -> {
            config.load();
            String original = config.read(RECIPES);
            config.replace(RECIPES, "\n\"38 iron_ingot\" = \"" + LEAD + "\"", "\n\"20 iron_ingot\" = \"netherite_ingot\"\n# shiny\n5x diamond: emerald, -1");
            config.replace(RECIPES, "\"10 #minecraft:logs\" = \"\"\n", "");
            config.replace(RECIPES, "makes = 50", "makes = 32");
            // A changed recipe has the last word
            config.write(MATERIALS, "iron_ingot = \"copper_ingot, -1\"");
            for (int i = 0; i < 2; i++) {
                config.load();
                config.assertProblems();
                config.assertNeeds(AK47, 20, Items.IRON_INGOT);
                config.assertNeeds(AK47, 20, Items.NETHERITE_INGOT);
                config.assertNeeds(AK47, 5, Items.EMERALD);
                config.assertNeeds(AK47, 6, AllItems.BRASS_INGOT.get());
                config.assertNeeds(AK47, 0, Items.DIAMOND);
                config.assertNeeds(AK47, 0, Items.OAK_LOG);
                config.assertNeeds(AK47, 0, Items.COPPER_INGOT);
                helper.assertValueEqual(config.loaded.get(AMMO).recipes().getFirst().makes(), 32, "ammo made");
                config.assertContains(RECIPES, """
                        [gun.ak47] ## AKM, changed
                        ## Original: 38 copper_ingot, 6 gold_ingot or create:brass_ingot, 10 #minecraft:logs
                        "20 iron_ingot" = "netherite_ingot"
                        # shiny
                        5x diamond: emerald, -1
                        "6 gold_ingot" = "create:brass_ingot"
                        """);
            }

            // Deleting a recipe brings the original back
            config.write(MATERIALS, "");
            config.write(RECIPES, config.read(RECIPES).replaceAll("(?s)\\[gun\\.ak47].*?\n\n", "").replace("makes = 32", "makes = 50"));
            config.load();
            config.assertStays(RECIPES, original);
            config.assertUnchanged(AK47);
        });
    }

    @GameTest(template = "empty")
    public static void recipesCanBeSwitchedOffAndAdded(GameTestHelper helper) {
        test(helper, config -> {
            config.write(RECIPES, """
                    # My recipes

                    # no rifles here
                    [gun.ak47]

                    # with zinc
                    [ammo.9mm.2]
                    makes = 20
                    8 create:zinc_ingot
                    1 gunpowder
                    [ammo.9mm.7]
                    "1 flint"
                    """);
            for (int i = 0; i < 2; i++) {
                config.load();
                config.assertProblems();
                helper.assertTrue(config.loaded.get(AK47).recipes().isEmpty(), "no recipe for the gun");
                List<Cost> ammo = config.loaded.get(AMMO).recipes();
                helper.assertValueEqual(ammo.stream().map(Cost::makes).toList(), List.of(50, 20, 1), "ammo made by each recipe");
                config.assertNeeds(ammo.get(1), 8, AllItems.ZINC_INGOT.get());
                config.assertNeeds(ammo.get(2), 1, Items.FLINT);
                config.assertContains(RECIPES, "\n# My recipes\n", "\n# no rifles here\n[gun.ak47] ## AKM, switched off\n## Original: 38 iron_ingot",
                        "\n# with zinc\n[ammo.9mm.2] ## 9mm Bullet, your own recipe\nmakes = 20\n");
            }
        });
    }

    @GameTest(template = "empty")
    public static void mistakesInRecipesKeepTheOriginal(GameTestHelper helper) {
        test(helper, config -> {
            for (String mistake : List.of("\"5 iorn_ingot\" = \"\"", "iron_ingot = \"\"", "\"5\" = \"\"", "makes = 200\n5 iron_ingot", "\"0 iron_ingot\"", "\"5 iron_ingot\" = \"-1\"")) {
                config.write(RECIPES, "[gun.ak47]\n" + mistake);
                config.load();
                config.assertProblems("");
                config.assertUnchanged(AK47);
                config.assertContains(RECIPES, "## PROBLEM: ");
            }
            List<String> dyes = Stream.of(DyeColor.values()).map(color -> "2 " + color.getName() + "_dye\n").toList();
            config.write(RECIPES, "[gun.ak47]\n" + String.join("", dyes.subList(0, 12)) + "[ammo.9mm]\n" + String.join("", dyes.subList(0, 9)));
            config.load();
            config.assertProblems();
            config.write(RECIPES, "[gun.ak47]\n" + String.join("", dyes.subList(0, 13)) + "[ammo.9mm]\n" + String.join("", dyes.subList(0, 10)));
            config.load();
            config.assertProblems("A recipe can have 12 different materials at most.", "A basin only has room for 9 different materials.");
            config.assertUnchanged(AK47);
            config.assertUnchanged(AMMO);
            config.write(RECIPES, """
                    5 iron_ingot
                    [gun.ak48]
                    5 iron_ingot
                    [ak47]
                    5 iron_ingot
                    [gun.ak47]
                    5 iron_ingot = "create:bras_ingot"
                    [gun.ak47]
                    6 iron_ingot
                    [gun.ak47.2]
                    7 iron_ingot
                    [ammo.9mm]
                    makes = many
                    5 iron_ingot
                    """);
            config.load();
            config.assertProblems("This belongs to no recipe.", "This is not the name of a recipe.",
                    "There is no item create:bras_ingot. Did you mean create:brass_ingot?", "There is already a recipe with this name.",
                    "Only ammo can have more than one recipe.", "This needs a number from 1 to ", "No gun pack has gun/tacz:ak48. Did you mean gun/tacz:ak47?");
            config.assertNeeds(AK47, 5, Items.IRON_INGOT); // Only one of the alternatives was wrong
            config.assertUnchanged(AMMO);
            String once = config.read(RECIPES);
            config.load();
            config.assertStays(RECIPES, once);
            helper.assertValueEqual(config.problems.size(), 7, "problems after loading it again");
        });
    }

    /** Updates of a gun pack reach the file, but not the recipes the player has changed. */
    @GameTest(template = "empty")
    public static void untouchedRecipesFollowTheGunPack(GameTestHelper helper) {
        test(helper, config -> {
            config.load();
            config.replace(RECIPES, "\n[gun.ak47]", "\n# my favourite\n[gun.ak47]");
            config.replace(RECIPES, "\"2 gunpowder\"", "\"3 gunpowder\"");
            config.originals = List.of(
                    config.craftable(AK47, config.cost(1, sized(7, Ingredient.of(Items.EMERALD)))),
                    config.craftable(AMMO, config.cost(10, sized(7, Ingredient.of(Items.EMERALD)))));
            config.load();
            config.assertProblems();
            config.assertNeeds(AK47, 7, Items.EMERALD);
            config.assertNeeds(AMMO, 0, Items.EMERALD);
            config.assertNeeds(AMMO, 3, Items.GUNPOWDER);
            config.assertContains(RECIPES, "\n# my favourite\n[gun.ak47] ## AKM ~", "\"7 emerald\" = \"\"\n",
                    "## Original: 7 emerald, makes 10\n");

            // The gun pack loses both. What the player has written stays for the day they come back.
            config.originals = List.of(config.craftable(Machines.gun("tacz:m4a1"), config.cost(1, sized(1, Ingredient.of(Items.FLINT)))));
            config.load();
            config.assertProblems();
            helper.assertFalse(config.read(RECIPES).contains("[gun.ak47]  ##"), "the untouched recipe is gone");
            config.assertContains(RECIPES, "[ammo.9mm] ## not in the gun pack at the moment\n", "\"3 gunpowder\" = \"\"\n");
        });
    }

    /** A copied recipe looks untouched, but it is not the original of the other gun. */
    @GameTest(template = "empty")
    public static void recipesCanBeCopied(GameTestHelper helper) {
        test(helper, config -> {
            TaczEntry m4a1 = Machines.gun("tacz:m4a1");
            config.originals = Stream.concat(config.originals.stream().limit(1),
                    Stream.of(config.craftable(m4a1, config.cost(1, sized(1, Ingredient.of(Items.FLINT)))))).toList();
            config.load();
            String ak47 = config.read(RECIPES).replaceAll("(?s).*(\\[gun\\.ak47].*?\n)\n.*", "$1");
            config.write(RECIPES, ak47.replace("ak47", "m4a1"));
            config.load();
            config.assertProblems();
            config.assertNeeds(m4a1, 38, Items.IRON_INGOT);
            config.assertUnchanged(AK47);
        });
    }

    @GameTest(template = "empty")
    public static void bigAmmoRecipesAreMadeInSteps(GameTestHelper helper) {
        test(helper, config -> {
            config.write(RECIPES, "[ammo.9mm]\nmakes = 100\n\"100 copper_ingot\"\n\"30 gunpowder\"");
            config.load();
            config.assertProblems();
            config.assertNeeds(AMMO, 50, Items.COPPER_INGOT);
            config.assertNeeds(AMMO, 15, Items.GUNPOWDER);
            helper.assertValueEqual(config.loaded.get(AMMO).recipes().getFirst().makes(), 50, "ammo made");
            config.assertContains(RECIPES, "[ammo.9mm] ## 9mm Bullet, changed, too large for a basin, so it makes 50 at a time\n");

            config.write(RECIPES, "[ammo.9mm]\nmakes = 1\n\"100 copper_ingot\"");
            config.load();
            config.assertProblems("A basin only has room for one stack of each material");
            config.assertNeeds(AMMO, 64, Items.COPPER_INGOT);

            config.write(RECIPES, "[ammo.9mm]\n1 dirt\n1 stone\n1 sand\n1 clay\n1 flint\n1 gravel\n1 snow\n1 ice\n1 glass\n1 stick");
            config.load();
            config.assertProblems("A basin only has room for 9 different materials.");
            config.assertUnchanged(AMMO);
        });
    }

    /** When a recipe needs brass as well as "gold or brass", brass must not end up where gold would do. */
    @GameTest(template = "empty")
    public static void machinesFillStrictIngredientsFirst(GameTestHelper helper) {
        test(helper, config -> {
            config.originals = List.of(config.craftable(AMMO, config.cost(1, sized(4, Ingredient.of(Items.GOLD_INGOT)),
                    sized(3, Ingredient.of(AllItems.BRASS_INGOT.get())), sized(1, Ingredient.of(Items.FLINT)))));
            config.load();
            List<Part> parts = config.loaded.get(AMMO).recipes().getFirst().parts();
            List<Integer> counts = parts.stream().map(Part::count).filter(count -> count != 1).toList();
            helper.assertValueEqual(counts, List.of(3, 4), "brass before gold or brass");

            // Two materials that become the same are added up
            config.write(MATERIALS, "gold_ingot = \"create:brass_ingot, -1\"");
            config.load();
            helper.assertValueEqual(config.loaded.get(AMMO).recipes().getFirst().parts().size(), 2, "materials");
            config.assertNeeds(AMMO, 7, AllItems.BRASS_INGOT.get());
        });
    }

    /** A data pack knows best what it wants, so materials.toml leaves it alone. The player can still change it. */
    @GameTest(template = "empty")
    public static void dataPackRecipesAreInTheFiles(GameTestHelper helper) {
        test(helper, config -> {
            config.originals = config.originals.stream().map(craftable -> craftable.with(craftable.recipes(), Craftable.Origin.DATA_PACK)).toList();
            config.write(MATERIALS, "iron_ingot = \"create:brass_ingot, -1\"");
            config.load();
            config.assertNeeds(AK47, 38, Items.IRON_INGOT);
            config.assertNeeds(AK47, 0, AllItems.BRASS_INGOT.get());
            helper.assertTrue(config.loaded.get(AK47).origin() == Craftable.Origin.DATA_PACK, "still the recipe of the data pack");
            config.assertContains(RECIPES, "[gun.ak47] ## AKM, from a data pack ~");
            config.replace(RECIPES, "38 iron_ingot", "39 iron_ingot");
            config.load();
            config.assertNeeds(AK47, 39, Items.IRON_INGOT);
            helper.assertTrue(config.loaded.get(AK47).origin() == Craftable.Origin.CONFIG, "now the recipe of the player");
        });
    }

    /** These are the files the game itself has written. The names are the ones in the tooltips of the guns. */
    @GameTest(template = "empty")
    public static void recipeFilesHaveTheNameOfTheGunPack(GameTestHelper helper) {
        test(helper, config -> {
            Path folder = FMLPaths.CONFIGDIR.get().resolve(CreateCraftTacz.MOD_ID).resolve("allrecipes");
            helper.assertValueEqual(Files.readAllLines(folder.resolve("tacz.toml")).getFirst(),
                    "## All recipes of TAC Zero Default Pack", "first line of tacz.toml");
            helper.assertValueEqual(Files.readAllLines(folder.resolve("testpack.toml")).getFirst(),
                    "## All recipes of testpack", "first line of a file without a gun pack");
        });
    }

    /**
     * Writes every recipe of the game to the files, changes all of them, and compares what comes back. That makes sure that
     * every material of every installed gun pack has a name the player can use.
     */
    @GameTest(template = "empty")
    public static void everyRecipeCanBeChanged(GameTestHelper helper) {
        test(helper, config -> {
            config.originals = TaczCatalog.entries().stream().map(entry -> {
                Recipe<?> recipe = helper.getLevel().getRecipeManager().byKey(RecipeGenerator.idFor(entry)).map(RecipeHolder::value).orElseThrow();
                ItemStack result = recipe.getResultItem(helper.getLevel().registryAccess());
                List<SizedIngredient> ingredients = recipe instanceof GunsmithAssemblyRecipe assembly ? assembly.ingredients()
                        : ((AmmoMixingRecipe) recipe).getIngredients().stream().map(ingredient -> sized(1, ingredient)).toList();
                return new Craftable(entry, result, List.of(config.names.cost(ingredients, result.getCount())), Craftable.Origin.GUN_PACK);
            }).toList();
            config.load();
            config.assertProblems();
            Map<TaczEntry, Craftable> before = config.loaded;
            try (Stream<Path> files = Files.list(config.folder.resolve("allrecipes"))) {
                for (Path file : files.toList()) {
                    // Without the notes the mod has to understand all of it, and with the dirt none of it is an original
                    Files.writeString(file, Files.readString(file).replaceAll("##.*", "").replaceAll("(?m)^(\\[.*])", "$1\n\"1 dirt\" = \"\""));
                }
            }
            config.load();
            config.assertProblems();
            List<String> differences = new ArrayList<>();
            before.forEach((entry, craftable) -> {
                List<Part> expected = new ArrayList<>(craftable.recipes().getFirst().parts());
                List<Part> changed = new ArrayList<>(config.loaded.get(entry).recipes().getFirst().parts());
                changed.removeIf(part -> part.materials().getFirst().name().equals("dirt"));
                boolean isSame = changed.size() == expected.size() && config.loaded.get(entry).origin() == Craftable.Origin.CONFIG
                        && craftable.recipes().getFirst().makes() == config.loaded.get(entry).recipes().getFirst().makes();
                for (int i = 0; isSame && i < expected.size(); i++) {
                    isSame = changed.get(i).equals(expected.get(i)) && Stream.of(expected.get(i).ingredient().getItems())
                            .allMatch(changed.get(i).ingredient());
                }
                if (!isSame) {
                    differences.add(entry + ": " + expected + " became " + changed);
                }
            });
            helper.assertTrue(differences.isEmpty(), StringUtils.abbreviate(differences.size() + " differences: " + differences, 800));
            CreateCraftTacz.LOGGER.info("Changed {} recipes through the config", before.size());
        });
    }
}
