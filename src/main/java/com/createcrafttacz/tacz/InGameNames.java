package com.createcrafttacz.tacz;

import com.createcrafttacz.CreateCraftTacz;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.tacz.guns.resource.DelegatingPackResources;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What players call an item or a gun pack. The game only knows the names of guns after a player has joined, and a dedicated
 * server never does. So this looks them up in the gun packs, whose files for clients are also there on a server.
 */
public final class InGameNames {
    private static final Pattern TRANSLATION_KEY = Pattern.compile("[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern FORMATTING = Pattern.compile("§.");

    /** The English texts of each namespace, by their translation keys. */
    private final Map<String, Map<String, String>> english = new HashMap<>();
    /** The name of the gun pack behind each namespace. */
    private final Map<String, String> gunPacks = new HashMap<>();

    public InGameNames(ResourceManager resources) {
        // TaCZ hands all gun packs to the game as one big pack
        List<PackResources> packs = resources.listPacks().flatMap(pack -> pack instanceof DelegatingPackResources all
                ? all.getChildren().stream() : Stream.<PackResources>empty()).toList();
        packs.forEach(pack -> pack.getNamespaces(PackType.CLIENT_RESOURCES).forEach(namespace -> readEnglish(pack, namespace)));
        resources.listPacks().forEach(pack -> List.of("tacz", "lrtactical").forEach(mod -> readEnglish(pack, mod)));
        for (PackResources pack : packs) {
            for (String namespace : pack.getNamespaces(PackType.CLIENT_RESOURCES)) {
                if (read(pack, namespace, "gunpack_info.json").get("name") instanceof JsonPrimitive name) {
                    text(namespace, name.getAsString()).ifPresent(text -> gunPacks.putIfAbsent(namespace, text));
                }
            }
        }
        // Some gun packs have a second namespace without a name
        Map<String, TreeSet<String>> others = new HashMap<>();
        for (PackResources pack : packs) {
            String name = gunPacks.getOrDefault(pack.packId(), pack.packId());
            pack.getNamespaces(PackType.SERVER_DATA).forEach(namespace ->
                    others.computeIfAbsent(namespace, key -> new TreeSet<>()).add(name));
        }
        others.forEach((namespace, names) -> gunPacks.putIfAbsent(namespace, modName(namespace).orElse(String.join(" and ", names))));
    }

    /** The name of the gun pack or mod that has the items of this namespace. */
    public String gunPack(String namespace) {
        return gunPacks.getOrDefault(namespace, modName(namespace).orElse(namespace));
    }

    /** Empty when the gun pack has forgotten to name it. */
    public Optional<String> of(TaczEntry entry) {
        return entry.translationKey().flatMap(key -> text(entry.id().getNamespace(), key));
    }

    /** The name of an item, or something like it when there is none. */
    public String of(ItemStack stack) {
        TaczEntry entry = TaczEntry.of(stack);
        if (entry != null) {
            return of(entry).orElse(entry.id().toString());
        }
        // A server that has just started does not know the names of modded items yet
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return text(id.getNamespace(), stack.getDescriptionId()).orElseGet(() ->
                Arrays.stream(id.getPath().split("[_/]")).map(StringUtils::capitalize).collect(Collectors.joining(" ")));
    }

    private static Optional<String> modName(String namespace) {
        return ModList.get().getModContainerById(namespace).map(mod -> mod.getModInfo().getDisplayName());
    }

    /**
     * The translation in the language of the game, or else in English.
     *
     * @param namespace whose texts to prefer, because many gun packs also have texts of other ones, and some are Chinese
     * @param key       some gun packs have the name itself in place of the key
     */
    private Optional<String> text(String namespace, String key) {
        String text = Stream.concat(Stream.ofNullable(english.get(namespace)), english.values().stream())
                .map(texts -> texts.get(key)).filter(Objects::nonNull).findFirst()
                .orElse(TRANSLATION_KEY.matcher(key).matches() ? "" : key);
        // On a client this gives what the player sees, but a dedicated server mixes up the texts of the gun packs
        if (FMLEnvironment.dist.isClient() || text.isEmpty()) {
            text = Language.getInstance().getOrDefault(key, text);
        }
        return Optional.of(FORMATTING.matcher(text).replaceAll("").replaceAll("\\s+", " ").strip())
                .filter(name -> !name.isEmpty());
    }

    private void readEnglish(PackResources pack, String namespace) {
        Map<String, String> texts = english.computeIfAbsent(namespace, key -> new HashMap<>());
        read(pack, namespace, "lang/en_us.json").asMap().forEach((key, text) -> {
            if (text.isJsonPrimitive()) {
                texts.putIfAbsent(key, text.getAsString());
            }
        });
    }

    /** Empty when there is no such file. */
    private static JsonObject read(PackResources pack, String namespace, String file) {
        IoSupplier<InputStream> resource = pack.getResource(PackType.CLIENT_RESOURCES, ResourceLocation.fromNamespaceAndPath(namespace, file));
        if (resource != null) {
            try (Reader reader = new InputStreamReader(resource.get(), StandardCharsets.UTF_8)) {
                if (JsonParser.parseReader(reader) instanceof JsonObject json) {
                    return json;
                }
            } catch (IOException | JsonParseException e) {
                CreateCraftTacz.LOGGER.debug("Cannot read {} of the gun pack {}", file, namespace, e);
            }
        }
        return new JsonObject();
    }
}
