package dev.emi.emi.registry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.RecipeInput;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

public final class EmiSyncedRecipes {
	private static final Index EMPTY = new Index(List.of(), Map.of(), Map.of());
	private static volatile Index index = EMPTY;

	private EmiSyncedRecipes() {
	}

	// A reload can read recipes while the client receives the next sync packet.
	private record Index(List<RecipeEntry<?>> entries, Map<Identifier, RecipeEntry<?>> byId,
			Map<RecipeType<?>, List<RecipeEntry<?>>> byType) {
	}

	public static void setRecipes(Collection<RecipeEntry<?>> entries) {
		List<RecipeEntry<?>> recipes = List.copyOf(entries);
		Map<Identifier, RecipeEntry<?>> byId = new HashMap<>();
		Map<RecipeType<?>, List<RecipeEntry<?>>> byType = new IdentityHashMap<>();
		for (RecipeEntry<?> entry : recipes) {
			byId.putIfAbsent(entry.id().getValue(), entry);
			byType.computeIfAbsent(entry.value().getType(), type -> new ArrayList<>()).add(entry);
		}
		byType.replaceAll((type, matches) -> List.copyOf(matches));
		index = new Index(recipes, byId, byType);
	}

	public static void clear() {
		index = EMPTY;
	}

	public static List<RecipeEntry<?>> values() {
		return index.entries;
	}

	public static RecipeEntry<?> get(Identifier id) {
		return id == null ? null : index.byId.get(id);
	}

	@SuppressWarnings("unchecked")
	public static <T extends Recipe<?>> List<RecipeEntry<T>> getAllOfType(RecipeType<T> type) {
		// Only recipes reporting this exact type are added to the immutable list.
		return (List<RecipeEntry<T>>) (List<?>) index.byType.getOrDefault(type, List.of());
	}

	public static <I extends RecipeInput, T extends Recipe<I>> List<RecipeEntry<T>> getAllMatches(
			RecipeType<T> type, I input, World world) {
		return getAllOfType(type).stream().filter(entry -> entry.value().matches(input, world)).toList();
	}

	public static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeEntry<T>> getFirstMatch(
			RecipeType<T> type, I input, World world) {
		for (RecipeEntry<T> entry : getAllOfType(type)) {
			if (entry.value().matches(input, world)) {
				return Optional.of(entry);
			}
		}
		return Optional.empty();
	}
}
