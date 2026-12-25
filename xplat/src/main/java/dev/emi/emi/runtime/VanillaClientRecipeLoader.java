package dev.emi.emi.runtime;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Stream;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import dev.emi.emi.EmiSyncedRecipeMaps;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.FallbackResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Parses the vanilla recipe data bundled with the Minecraft client, for display
 * only. It cannot know the real recipe set on a server that sends no recipes.
 * This must not mutate the client's registries or crafting permissions.
 */
public final class VanillaClientRecipeLoader {
    private VanillaClientRecipeLoader() {}

    public static RecipeMap load(RegistryAccess registryAccess) {
        SortedMap<Identifier, Recipe<?>> recipes = new TreeMap<>();
        // Vanilla recipes depend on vanilla item tags. Build a separate
        // serialization lookup using the tags from the vanilla built-in pack,
        // rather than assuming the connected server's tags match vanilla.
        // VanillaPackResources.asResourceManager() is CLIENT_RESOURCES-only in
        // Minecraft 26.3.  Recipes and tags live in SERVER_DATA; constructing
        // a server-data manager over the built-in vanilla pack is essential.
        FallbackResourceManager resources = new FallbackResourceManager(PackType.SERVER_DATA, "minecraft");
        resources.push(ServerPacksSource.createVanillaPackSource().fullResources());
        try {
            // Keep an independent vanilla tag snapshot for EMI's browser.
            // Do not mutate the remote server's registry/tag state.
            VanillaRecipeTags.load(resources);
            // The vanilla pending lookup exposes unbound named sets until applied.
            // Bind private sets instead; applying pending tags would change the server connection.
            HolderLookup.Provider provider = HolderLookup.Provider.create(registryAccess.registries()
                    .<HolderLookup.RegistryLookup<?>>map(entry -> fallbackLookup(resources, entry.value())));
            RegistryOps<JsonElement> ops = provider.createSerializationContext(JsonOps.INSTANCE);
            // Minecraft 26.3 removed SimpleJsonResourceReloadListener.scanDirectory.
            // Enumerate the bundled recipe JSON files directly and decode them
            // against the same isolated vanilla-tag registry lookup.
            Map<Identifier, Resource> files = resources.listResources("recipe",
                    id -> id.getPath().startsWith("recipe/") && id.getPath().endsWith(".json"));
            EmiLog.info("Found " + files.size() + " bundled vanilla recipe JSON files in server-data resources");
            for (Map.Entry<Identifier, Resource> entry : files.entrySet()) {
                Identifier fileId = entry.getKey();
                String path = fileId.getPath();
                String recipePath = path.substring("recipe/".length(), path.length() - ".json".length());
                if (recipePath.isEmpty()) {
                    continue;
                }
                Identifier recipeId = Identifier.fromNamespaceAndPath(fileId.getNamespace(), recipePath);
                try (java.io.Reader reader = entry.getValue().openAsReader()) {
                    Recipe.DIRECT_CODEC.parse(ops, JsonParser.parseReader(reader))
                            .resultOrPartial(message -> EmiLog.warn("Skipping vanilla recipe " + recipeId + ": " + message))
                            .ifPresent(recipe -> recipes.put(recipeId, recipe));
                } catch (Exception | LinkageError e) {
                    EmiLog.warn("Skipping vanilla recipe " + recipeId + ": " + e);
                }
            }
        } catch (Exception | LinkageError e) {
            EmiLog.warn("Unable to parse client-bundled vanilla recipe fallback: " + e);
            return null;
        }

        List<RecipeHolder<?>> holders = new ArrayList<>(recipes.size());
        recipes.forEach((id, recipe) -> holders.add(new RecipeHolder<>(
                ResourceKey.create(Registries.RECIPE, id), recipe)));
        EmiLog.info("Loaded " + holders.size() + " bundled vanilla recipe fallbacks");
        if (holders.isEmpty()) {
            return null;
        }
        RecipeMap map = EmiSyncedRecipeMaps.fromHolders(holders);
        // Check the full vanilla dataset, not just the crafting grid. If a
        // category is missing, the log now distinguishes pack/codec omissions
        // from a later EMI plugin or index problem.
        EmiLog.info("[EMI] Vanilla serverless recipes by type: crafting=" + map.byType(RecipeType.CRAFTING).size()
                + ", smelting=" + map.byType(RecipeType.SMELTING).size()
                + ", blasting=" + map.byType(RecipeType.BLASTING).size()
                + ", smoking=" + map.byType(RecipeType.SMOKING).size()
                + ", campfire=" + map.byType(RecipeType.CAMPFIRE_COOKING).size()
                + ", stonecutting=" + map.byType(RecipeType.STONECUTTING).size()
                + ", smithing=" + map.byType(RecipeType.SMITHING).size()
                + ", brewing=" + map.byType(RecipeType.BREWING).size());
        return map;
    }

    private static <T> HolderLookup.RegistryLookup<T> fallbackLookup(ResourceManager resources, Registry<T> registry) {
        var contents = TagLoader.loadTagsForRegistry(resources, registry.key(), (id, required) -> registry.get(id));
        if (contents.isEmpty()) {
            return registry;
        }

        Map<TagKey<T>, HolderSet.Named<T>> tags = new HashMap<>();
        contents.forEach((key, values) -> tags.put(key, new BoundRecipeTag<>(registry, key, values)));
        return new FallbackLookup<>(registry, tags);
    }

    private record FallbackLookup<T>(HolderLookup.RegistryLookup<T> parent, Map<TagKey<T>, HolderSet.Named<T>> tags)
            implements HolderLookup.RegistryLookup.Delegate<T> {
        @Override
        public Optional<HolderSet.Named<T>> get(TagKey<T> key) {
            return Optional.ofNullable(tags.get(key));
        }

        @Override
        public Stream<HolderSet.Named<T>> listTags() {
            return tags.values().stream();
        }
    }

    private static final class BoundRecipeTag<T> extends HolderSet.Named<T> {
        private BoundRecipeTag(Registry<T> registry, TagKey<T> key, List<Holder<T>> values) {
            super(registry, key);
            bind(values);
        }

        @Override
        public boolean contains(Holder<T> holder) {
            // The shared element holders still carry the server's tag membership.
            return contents().contains(holder);
        }
    }
}
