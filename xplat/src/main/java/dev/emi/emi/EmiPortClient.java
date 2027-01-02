package dev.emi.emi;

import java.util.Optional;
import java.util.Random;
import java.util.stream.Stream;

import dev.emi.emi.mixin.accessor.SmithingTransformRecipeAccessor;
import dev.emi.emi.runtime.EmiLog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

public class EmiPortClient {
	public static BannerPatternLayers addRandomBanner(BannerPatternLayers patterns, Random random) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return patterns;
		}
		Registry<BannerPattern> registry = level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
		if (registry.size() == 0) {
			return patterns;
		}
		Optional<Holder.Reference<BannerPattern>> pattern = registry.get(random.nextInt(registry.size()));
		DyeColor[] colors = DyeColor.values();
		return pattern.map(p -> new BannerPatternLayers.Builder().addAll(patterns)
			.add(p, colors[random.nextInt(colors.length)]).build()).orElse(patterns);
	}

	public static Registry<Enchantment> getEnchantmentRegistry() {
		return Minecraft.getInstance().level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
	}

	public static ItemStack getOutput(Recipe<?> recipe) {
		try {
			ItemStack result = assembleExample(recipe);
			if (!result.isEmpty()) {
				return result;
			}
		} catch (RuntimeException e) {
			// Dynamic recipes may require a complete input grid.
			EmiLog.LOG.debug("Using recipe display for {}", recipe.getClass().getName(), e);
		}

		ClientLevel level = Minecraft.getInstance().level;
		if (level != null) {
			ContextMap context = SlotDisplayContext.fromLevel(level);
			for (RecipeDisplay display : recipe.display()) {
				ItemStack result = display.result().resolveForFirstStack(context);
				if (!result.isEmpty()) {
					return result.copy();
				}
			}
		}
		return ItemStack.EMPTY;
	}

	private static ItemStack assembleExample(Recipe<?> recipe) {
		if (recipe instanceof SmithingTransformRecipe transform) {
			return ((SmithingTransformRecipeAccessor) transform).getResult().create();
		}
		if (recipe instanceof SmithingRecipe smithing) {
			ItemStack base = example(smithing.baseIngredient());
			if (base.isEmpty()) {
				return ItemStack.EMPTY;
			}
			ItemStack template = smithing.templateIngredient().map(EmiPortClient::example).orElse(ItemStack.EMPTY);
			ItemStack addition = smithing.additionIngredient().map(EmiPortClient::example).orElse(ItemStack.EMPTY);
			return smithing.assemble(new SmithingRecipeInput(template, base, addition));
		}
		if (recipe instanceof SingleItemRecipe single) {
			return single.assemble(new SingleRecipeInput(example(single.input())));
		}
		if (recipe instanceof CraftingRecipe crafting) {
			return crafting.assemble(CraftingInput.EMPTY);
		}
		return ItemStack.EMPTY;
	}

	private static ItemStack example(Ingredient ingredient) {
		return ingredient.items().findFirst().map(holder -> new ItemStack(holder.value())).orElse(ItemStack.EMPTY);
	}

	public static void focus(EditBox widget, boolean focused) {
		Minecraft client = Minecraft.getInstance();
		Screen screen = client == null ? null : client.gui.screen();
		if (screen != null && (screen.getFocused() == widget) != focused) {
			screen.setFocused(null);
		}
		widget.setFocused(focused);
	}

	public static Stream<Item> getDisabledItems() {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return Stream.empty();
		}
		FeatureFlagSet features = level.enabledFeatures();
		return EmiPort.getItemRegistry().stream().filter(item -> !item.isEnabled(features));
	}
}
