package dev.emi.emi.recipe;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.emi.emi.EmiPort;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.ListEmiIngredient;
import dev.emi.emi.runtime.EmiLog;
import dev.emi.emi.runtime.EmiReloadManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Modest Meals 3.9 defines its recipes in a synced meal type manager, not in
 * the single special crafting recipe. Use its own ingredient rules and tags.
 * Reflection targets only the optional mod's public API.
 */
public final class ModestMealsRecipes {
    private static final String ROOT = "com.evandev.modest_meals.";

    private ModestMealsRecipes() {}

    // The mod can send its food data after the normal recipe sync. Its manager
    // publishes a new immutable crafting list whenever that snapshot changes.
    private record Snapshot(Method accessor, List<?> types) {}
    private static volatile Snapshot snapshot;
    private static int ticks;

    public static void tick(boolean inWorld) {
        Snapshot previous = snapshot;
        if (previous == null) return;
        if (!inWorld) {
            snapshot = null;
            return;
        }
        if (++ticks < 20) return;
        ticks = 0;
        if (!EmiReloadManager.isLoaded()) return;
        try {
            List<?> current = (List<?>) previous.accessor().invoke(null);
            if (current != previous.types() && !current.equals(previous.types())) {
                snapshot = null;
                EmiReloadManager.reload();
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            snapshot = null;
            EmiLog.error("Cannot refresh Modest Meals after food sync", e);
        }
    }

    static void register(EmiRegistry registry) {
        try {
            Class<?> manager = Class.forName(ROOT + "food.meal.MealTypeManager");
            Class<?> type = Class.forName(ROOT + "food.meal.MealType");
            Class<?> viewer = Class.forName(ROOT + "compat.viewer.MealViewerIngredients");
            Method fits = viewer.getMethod("fits", type, ItemStack.class);
            Method crafting = manager.getMethod("craftingTable");
            List<?> craftingTypes = (List<?>) crafting.invoke(null);
            snapshot = new Snapshot(crafting, craftingTypes);
            List<?> pool = (List<?>) viewer.getMethod("pool").invoke(null);
            int count = 0;
            for (String station : List.of("craftingTable", "cookingPot", "vat", "oven")) {
                Method method;
                try {
                    method = manager.getMethod(station);
                } catch (NoSuchMethodException absent) {
                    continue;
                }
                EmiRecipeCategory category = null;
                List<?> meals = method.equals(crafting) ? craftingTypes : (List<?>) method.invoke(null);
                for (Object meal : meals) {
                    try {
                        Optional<?> resolved = (Optional<?>) get(meal, "resolveItem");
                        if (resolved.isEmpty()) continue;
                        Item item = (Item) resolved.get();
                        EmiStack output = EmiStack.of(item, (int) get(meal, "servings"));
                        List<EmiStack> choices = new ArrayList<>();
                        for (Object candidate : pool) {
                            if ((boolean) fits.invoke(null, meal, candidate)) choices.add(EmiStack.of((ItemStack) candidate));
                        }
                        if (choices.isEmpty() || output.isEmpty()) continue;
                        EmiIngredient filling = options(choices);
                        Identifier id = (Identifier) get(meal, "id");
                        Optional<?> shape = (Optional<?>) get(meal, "shape");
                        List<List<EmiIngredient>> layouts = shape.isPresent()
                                ? List.of(shaped(shape.get(), filling)) : shapeless(meal, filling);
                        if (layouts.isEmpty()) continue;
                        if (category == null) {
                            category = new EmiRecipeCategory(EmiPort.id("emi", "meals/" + station.toLowerCase(java.util.Locale.ROOT)), output);
                            registry.addCategory(category);
                            if (station.equals("craftingTable")) registry.addWorkstation(category, EmiStack.of(Items.CRAFTING_TABLE));
                        }
                        for (List<EmiIngredient> grid : layouts) {
                            Identifier key = EmiPort.id("emi", "/meals/" + id.getNamespace() + "/" + id.getPath() + "/" + grid.size());
                            registry.addRecipe(new Meal(category, grid, output, key, shape.isEmpty()));
                            count++;
                        }
                    } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                        EmiLog.error("Cannot display a Modest Meals recipe for " + station, e);
                    }
                }
            }
            EmiLog.info("Modest Meals: " + count + " meal layouts registered");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            EmiLog.error("Modest Meals viewer API unavailable", e);
        }
    }

    private static Object get(Object owner, String name) throws ReflectiveOperationException {
        return owner.getClass().getMethod(name).invoke(owner);
    }

    private static EmiIngredient options(List<EmiStack> stacks) {
        if (stacks.isEmpty()) throw new IllegalArgumentException("No items match this meal ingredient");
        return stacks.size() == 1 ? stacks.getFirst() : new ListEmiIngredient(stacks, 1);
    }

    private static EmiIngredient display(Object matcher) throws ReflectiveOperationException {
        return options(((List<?>) get(matcher, "displayStacks")).stream()
                .map(ItemStack.class::cast).filter(s -> !s.isEmpty()).map(EmiStack::of).toList());
    }

    private static List<EmiIngredient> shaped(Object shape, EmiIngredient filling) throws ReflectiveOperationException {
        if ((int) get(shape, "width") > 3 || (int) get(shape, "height") > 3) {
            throw new IllegalArgumentException("Meal layout exceeds 3x3");
        }
        Method symbolAt = shape.getClass().getMethod("symbolAt", int.class, int.class);
        Method isAny = shape.getClass().getMethod("isAny", char.class);
        Method pinnedAt = shape.getClass().getMethod("pinnedAt", char.class);
        List<EmiIngredient> grid = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            char symbol = (char) symbolAt.invoke(shape, i / 3, i % 3);
            if (symbol == ' ') grid.add(EmiStack.EMPTY);
            else if ((boolean) isAny.invoke(shape, symbol)) grid.add(filling);
            else grid.add(display(((Optional<?>) pinnedAt.invoke(shape, symbol)).orElseThrow()));
        }
        return List.copyOf(grid);
    }

    private static List<List<EmiIngredient>> shapeless(Object meal, EmiIngredient filling) throws ReflectiveOperationException {
        List<EmiIngredient> base = new ArrayList<>();
        for (Object entry : (List<?>) get(meal, "base")) {
            EmiIngredient ingredient = display(get(entry, "active"));
            int count = (int) get(entry, "count");
            if (count < 1 || base.size() + (long) count > 9) return List.of();
            for (int i = 0; i < count; i++) base.add(ingredient);
        }
        int min = Math.max(1, (int) get(meal, "minIngredients"));
        int max = Math.min(9 - base.size(), (int) get(meal, "maxIngredients"));
        List<List<EmiIngredient>> variants = new ArrayList<>();
        for (int n = min; n <= max; n++) {
            List<EmiIngredient> grid = new ArrayList<>(base);
            for (int i = 0; i < n; i++) grid.add(filling);
            variants.add(List.copyOf(grid));
        }
        return variants;
    }

    // Variable fillings, item overrides and combinations are resolved by the mod at craft time.
    private static final class Meal extends EmiCraftingRecipe {
        private final EmiRecipeCategory category;

        Meal(EmiRecipeCategory category, List<EmiIngredient> grid, EmiStack output, Identifier id, boolean shapeless) {
            super(grid, output, id, shapeless);
            this.category = category;
        }

        @Override public EmiRecipeCategory getCategory() { return category; }
        @Override public boolean supportsRecipeTree() { return false; }
        @Override public boolean hideCraftable() { return true; }
    }
}
