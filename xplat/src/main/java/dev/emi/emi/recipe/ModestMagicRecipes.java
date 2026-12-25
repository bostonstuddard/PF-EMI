package dev.emi.emi.recipe;

import java.util.ArrayList;
import java.util.List;

import dev.emi.emi.EmiPort;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.ListEmiIngredient;
import dev.emi.emi.api.widget.GeneratedSlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.emi.emi.runtime.EmiLog;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;

/** Client displays backed by Modest Magic's synchronized 26.3 recipes. */
public final class ModestMagicRecipes {
    private static final String PREFIX = "com.baisylia.modestmagic.recipe.custom.";

    private ModestMagicRecipes() {}

    static void register(EmiRegistry registry) {
        RecipeMap map = registry.getRecipeMap();
        if (map == null) return;
        EmiStack altar = EmiStack.of(EmiPort.getItemRegistry().getValue(EmiPort.id("modestmagic", "altar")));
        EmiStack pedestal = EmiStack.of(EmiPort.getItemRegistry().getValue(EmiPort.id("modestmagic", "pedestal")));
        EmiRecipeCategory category = new EmiRecipeCategory(EmiPort.id("emi", "infusing"), altar);
        int added = 0;
        for (RecipeHolder<?> holder : map.values()) {
            Object recipe = holder.value();
            Class<?> type = recipe.getClass();
            if (!type.getName().equals(PREFIX + "InfusingRecipe")) continue;
            try {
                // InfusingRecipe has no vanilla placement info. Read the mod's public accessors
                // without linking EMI to an optional mod on installations where it is absent.
                List<EmiIngredient> inputs = new ArrayList<>();
                inputs.add(EmiIngredient.of((Ingredient) type.getMethod("getBase").invoke(recipe)));
                for (Object value : (List<?>) type.getMethod("getIngredients").invoke(recipe)) {
                    inputs.add(EmiIngredient.of((Ingredient) value));
                }
                List<EmiStack> outputs = ((List<?>) type.getMethod("getResults").invoke(recipe)).stream()
                        .map(ItemStack.class::cast).filter(stack -> !stack.isEmpty()).map(EmiStack::of).toList();
                if (inputs.stream().anyMatch(EmiIngredient::isEmpty) || outputs.isEmpty()) continue;
                if (added == 0) {
                    registry.addCategory(category);
                    if (!altar.isEmpty()) registry.addWorkstation(category, altar);
                    if (!pedestal.isEmpty()) registry.addWorkstation(category, pedestal);
                }
                registry.addRecipe(new Infusion(category, holder.id().identifier(), List.copyOf(inputs), outputs));
                added++;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                EmiLog.error("Cannot display Modest Magic infusion " + holder.id(), e);
            }
        }
        EmiLog.info("Modest Magic: " + added + " synchronized infusions registered");
    }

    private record Infusion(EmiRecipeCategory category, Identifier id, List<EmiIngredient> inputs,
            List<EmiStack> outputs) implements EmiRecipe {
        @Override public EmiRecipeCategory getCategory() { return category; }
        @Override public Identifier getId() { return id; }
        @Override public List<EmiIngredient> getInputs() { return inputs; }
        @Override public List<EmiStack> getOutputs() { return outputs; }
        @Override public boolean hideCraftable() { return true; }
        @Override public int getDisplayWidth() { return 134; }
        @Override public int getDisplayHeight() {
            return Math.max(36, Math.max((inputs.size() + 2) / 4, outputs.size()) * 18);
        }
        @Override public void addWidgets(WidgetHolder widgets) {
            int center = getDisplayHeight() / 2 - 9;
            widgets.addSlot(inputs.getFirst(), 0, center);
            for (int i = 1; i < inputs.size(); i++) {
                widgets.addSlot(inputs.get(i), 20 + (i - 1) % 4 * 18, (i - 1) / 4 * 18);
            }
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 92, center);
            for (int i = 0; i < outputs.size(); i++) {
                widgets.addSlot(outputs.get(i), 116, center + i * 18 - (outputs.size() - 1) * 9).recipeContext(this);
            }
        }
    }

    public static boolean isTablet(SmithingRecipe recipe) {
        return recipe.getClass().getName().equals(PREFIX + "TabletSmithingRecipe");
    }

    // The first item of the durability tag is not necessarily enchantable by this tablet.
    // Keep each eligible base paired with its own result, never a cross-product.
    public static EmiRecipe tablet(SmithingRecipe recipe) {
        EmiIngredient template = recipe.templateIngredient().map(EmiIngredient::of).orElse(EmiStack.EMPTY);
        EmiIngredient addition = recipe.additionIngredient().map(EmiIngredient::of).orElse(EmiStack.EMPTY);
        ItemStack first = template.getEmiStacks().getFirst().getItemStack();
        ItemStack third = addition.getEmiStacks().getFirst().getItemStack();
        List<EmiStack> bases = new ArrayList<>();
        List<EmiStack> results = new ArrayList<>();
        for (EmiStack base : EmiIngredient.of(recipe.baseIngredient()).getEmiStacks()) {
            if (base.isEmpty()) continue;
            ItemStack result = recipe.assemble(new SmithingRecipeInput(first, base.getItemStack(), third));
            if (!result.isEmpty()) {
                bases.add(base);
                results.add(EmiStack.of(result));
            }
        }
        if (bases.isEmpty()) throw new IllegalArgumentException("No compatible bases for " + EmiPort.getId(recipe));
        Identifier id = EmiPort.getId(recipe);
        return new EmiRecipe() {
            private final List<EmiIngredient> inputs = List.of(template, new ListEmiIngredient(bases, 1), addition);
            @Override public Identifier getId() { return id; }
            @Override public EmiRecipeCategory getCategory() { return VanillaEmiRecipeCategories.SMITHING; }
            @Override public List<EmiIngredient> getInputs() { return inputs; }
            @Override public List<EmiStack> getOutputs() { return results; }
            @Override public int getDisplayWidth() { return 112; }
            @Override public int getDisplayHeight() { return 18; }
            @Override public boolean supportsRecipeTree() { return false; }
            @Override public boolean hideCraftable() { return true; }
            @Override public void addWidgets(WidgetHolder widgets) {
                int seed = id.hashCode();
                widgets.addSlot(template, 0, 0);
                widgets.add(new GeneratedSlotWidget(r -> bases.get(r.nextInt(bases.size())), seed, 18, 0));
                widgets.addSlot(addition, 36, 0);
                widgets.addTexture(EmiTexture.EMPTY_ARROW, 62, 1);
                widgets.add(new GeneratedSlotWidget(r -> results.get(r.nextInt(results.size())), seed, 94, 0))
                        .recipeContext(this);
            }
        };
    }
}
