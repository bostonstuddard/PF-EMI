package dev.emi.emi.recipe;

import java.util.ArrayList;
import java.util.List;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.SlotDisplay;

/** Narrow exception for JEI subtypes of plain vanilla ingredients in custom-data recipes. */
public final class EmiSubtypeInputs {
    private EmiSubtypeInputs() {}

    public static boolean applies(EmiRecipe recipe) {
        if (recipe.getClass() != EmiShapedRecipe.class && recipe.getClass() != EmiShapelessRecipe.class) return false;
        if (recipe.getOutputs().getFirst().get(DataComponents.CUSTOM_DATA) == null) return false;
        boolean eligible = false;
        List<EmiIngredient> inputs = recipe.getInputs();
        for (int i = 0; i < inputs.size(); i++) {
            EmiIngredient input = inputs.get(i);
            if (input.isEmpty()) continue;
            if (input.getAmount() != 1) return false;
            if (input instanceof EmiStack stack && plain(recipe, i, stack) != null) eligible = true;
        }
        return eligible;
    }

    private static Ingredient plain(EmiRecipe recipe, int slot, EmiStack expected) {
        if (!Comparison.usesJeiItemSubtype(expected) || !expected.getComponentChanges().isEmpty()
                || slot < 0 || slot >= recipe.getInputs().size() || recipe.getInputs().get(slot) != expected) return null;
        Ingredient original = null;
        if (recipe.getClass() == EmiShapedRecipe.class) {
            original = ((EmiShapedRecipe) recipe).sourceIngredient(slot);
        } else if (recipe.getClass() == EmiShapelessRecipe.class) {
            original = ((EmiShapelessRecipe) recipe).sourceIngredient(slot);
        }
        return original != null && original.getSingleItem().isPresent()
                && original.display() instanceof SlotDisplay.TagSlotDisplay tag && tag.tag().unwrapKey().isEmpty()
                ? original : null;
    }

    public static boolean accepts(EmiRecipe recipe, int slot, EmiStack expected, EmiStack candidate) {
        if (expected.getKey() != candidate.getKey() || !Comparison.usesJeiItemSubtype(candidate)
                || candidate.get(DataComponents.CUSTOM_DATA) == null
                || (!(recipe instanceof EmiShapedRecipe) && !(recipe instanceof EmiShapelessRecipe))
                || recipe.getOutputs().getFirst().get(DataComponents.CUSTOM_DATA) == null) return false;
        Ingredient original = plain(recipe, slot, expected);
        return original != null && original.test(candidate.getItemStack());
    }

    private static byte[][] choices(EmiRecipe recipe, List<EmiStack> sources) {
        List<EmiIngredient> inputs = recipe.getInputs();
        byte[][] edges = new byte[inputs.size()][];
        for (int i = 0; i < inputs.size(); i++) {
            EmiIngredient input = inputs.get(i);
            if (input.isEmpty()) continue;
            edges[i] = new byte[sources.size()];
            for (int s = 0; s < sources.size(); s++) {
                EmiStack candidate = sources.get(s);
                for (EmiStack expected : input.getEmiStacks()) {
                    if (expected.isEqual(candidate)) {
                        edges[i][s] = 1;
                        break;
                    }
                    if (accepts(recipe, i, expected, candidate)) edges[i][s] = 2;
                }
            }
        }
        return edges;
    }

    public static List<Boolean> availability(EmiRecipe recipe, List<EmiStack> sources, long batches) {
        byte[][] edges = choices(recipe, sources);
        int[] capacity = new int[sources.size()];
        for (int i = 0; i < capacity.length; i++) {
            capacity[i] = (int) Math.min(edges.length, sources.get(i).getAmount() / Math.max(1L, batches));
        }
        int[] assignment = SlotAllocation.assign(edges, capacity);
        List<Boolean> result = new ArrayList<>(edges.length);
        for (int i = 0; i < edges.length; i++) result.add(edges[i] == null || assignment[i] >= 0);
        return result;
    }

    public static List<ItemStack> fill(EmiRecipe recipe, List<Slot> slots, List<Slot> grid, long requested) {
        // Never merge different components just because they share a JEI subtype.
        List<EmiStack> sources = new ArrayList<>();
        outer: for (Slot slot : slots) {
            ItemStack item = slot.getItem();
            if (item.isEmpty()) continue;
            for (EmiStack source : sources) {
                if (ItemStack.isSameItemSameComponents(item, source.getItemStack())) {
                    source.setAmount(source.getAmount() + item.getCount());
                    continue outer;
                }
            }
            sources.add(EmiStack.of(item));
        }
        byte[][] edges = choices(recipe, sources);
        if (requested <= 0 || edges.length > grid.size()) return null;
        int limit = (int) Math.min(Integer.MAX_VALUE, requested);
        for (int i = 0; i < edges.length; i++) {
            if (edges[i] == null) continue;
            if (grid.get(i) == null) return null;
            limit = Math.min(limit, grid.get(i).getMaxStackSize());
        }
        // Maximize complete batches. A slot cannot mix distinct variants.
        int low = 0;
        int[] best = null;
        while (low < limit) {
            int batches = low + (limit - low - 1) / 2 + 1;
            int[] capacity = new int[sources.size()];
            for (int s = 0; s < sources.size(); s++) {
                EmiStack source = sources.get(s);
                if (source.getItemStack().getMaxStackSize() >= batches) {
                    capacity[s] = (int) Math.min(edges.length, source.getAmount() / batches);
                }
            }
            int[] assignment = SlotAllocation.assign(edges, capacity);
            boolean complete = true;
            for (int i = 0; i < edges.length; i++) {
                if (edges[i] != null && assignment[i] < 0) complete = false;
            }
            if (complete) {
                best = assignment;
                low = batches;
            } else {
                limit = batches - 1;
            }
        }
        if (best == null) return null;
        List<ItemStack> desired = new ArrayList<>(edges.length);
        for (int s : best) {
            desired.add(s < 0 ? ItemStack.EMPTY : sources.get(s).getItemStack().copyWithCount(low));
        }
        return desired;
    }
}
