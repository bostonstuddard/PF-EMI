package dev.emi.emi.jemi.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jetbrains.annotations.Nullable;

import com.google.common.collect.Lists;

import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.config.FluidUnit;
import dev.emi.emi.jemi.JemiStack;
import dev.emi.emi.jemi.JemiUtil;
import dev.emi.emi.jemi.impl.JemiRecipeSlot.IngredientRenderer;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.ingredient.IRecipeSlotRichTooltipCallback;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

public class JemiIngredientAcceptor implements IIngredientAcceptor<JemiIngredientAcceptor> {
	public static final Pattern FLUID_END = Pattern.compile("(^|\\s)([\\d,]+)\\s*mB$");
	public final RecipeIngredientRole role;
	public boolean catalyst;
	public final List<EmiStack> stacks = Lists.newArrayList();

	public JemiIngredientAcceptor(RecipeIngredientRole role) {
		this.role = role;
	}

	@SuppressWarnings({"rawtypes", "unchecked", "removal"})
	public void coerceStacks(IRecipeSlotRichTooltipCallback callback, Map<IIngredientType<?>, IngredientRenderer<?>> renderers) {
		if (callback == null && (renderers == null || renderers.isEmpty())) {
			return;
		}
		for (EmiStack stack : stacks) {
			if (!(stack instanceof JemiStack || stack.getKey() instanceof Fluid)) {
				continue;
			}
			ITypedIngredient<?> typed = JemiUtil.getTyped(stack).orElse(null);
			if (typed == null) {
				continue;
			}
			IngredientRenderer renderer = renderers == null ? null : renderers.get(typed.getType());
			List<Component> lines = List.of();
			if (renderer != null) {
				Minecraft client = Minecraft.getInstance();
				lines = renderer.renderer().getTooltip(typed.getIngredient(),
						net.minecraft.world.item.Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL);
			}
			if (callback != null) {
				JemiTooltipBuilder tooltip = new JemiTooltipBuilder();
				if (lines.isEmpty()) {
					tooltip.add(stack.getName());
				} else {
					tooltip.addAll(lines);
				}
				callback.onRichTooltip(new JemiRecipeSlot(role, stack), tooltip);
				lines = tooltip.getTextLines();
			}
			readFluidAmount(stack, lines);
		}
	}

	private static void readFluidAmount(EmiStack stack, List<Component> lines) {
		// Ignore capacity and other descriptions below the name and amount.
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			Component line = lines.get(i);
			if (line == null) {
				continue;
			}
			Matcher matcher = FLUID_END.matcher(line.getString());
			if (matcher.find()) {
				try {
					long amount = Long.parseLong(matcher.group(2).replace(",", ""));
					if (amount > 0 && amount != stack.getAmount()) {
						stack.setAmount(amount);
					}
					return;
				} catch (NumberFormatException e) {
					// A mod's tooltip may contain a number outside the range of a long.
				}
			}
		}
	}

	public EmiIngredient build() {
		return EmiIngredient.of(stacks);
	}

	@Override
	public ContextMap getContextMap() {
		Minecraft mc = Minecraft.getInstance();
		Level level = mc.level;
		return level != null
			? SlotDisplayContext.fromLevel(level)
			: ContextMap.EMPTY;
	}

	@Override
	public JemiIngredientAcceptor add(SlotDisplay display) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) {
			for (ItemStack stack : display.resolveForStacks(getContextMap())) {
				addStack(EmiStack.of(stack));
			}
		}
		return this;
	}

	@Override
	public <I> JemiIngredientAcceptor add(IIngredientType<I> ingredientType, SlotDisplay display) {
		return add(display);
	}

	@Override
	public JemiIngredientAcceptor add(ItemStack stack) {
		addStack(EmiStack.of(stack));
		return this;
	}

	@Override
	public JemiIngredientAcceptor add(ItemLike item) {
		addStack(EmiStack.of(new ItemStack(item)));
		return this;
	}

	@Override
	public JemiIngredientAcceptor add(ItemStackTemplate template) {
		addStack(EmiStack.of(template.create()));
		return this;
	}

	@Override
	public JemiIngredientAcceptor add(Fluid fluid) {
		addStack(EmiStack.of(fluid, FluidUnit.BUCKET));
		return this;
	}

	@Override
	public JemiIngredientAcceptor add(Fluid fluid, long amount) {
		addStack(EmiStack.of(fluid, amount));
		return this;
	}

	@Override
	public JemiIngredientAcceptor add(Fluid fluid, long amount, DataComponentPatch componentChanges) {
		addStack(EmiStack.of(fluid, componentChanges, amount));
		return this;
	}

	@Override
	public JemiIngredientAcceptor add(Ingredient ingredient) {
		ingredient.items().forEach(holder -> addStack(EmiStack.of(new ItemStack(holder))));
		return this;
	}

	@Override
	public <I> JemiIngredientAcceptor add(IIngredientType<I> ingredientType, Ingredient ingredient) {
		return add(ingredient);
	}

	@Override
	public <I> JemiIngredientAcceptor add(ITypedIngredient<I> typedIngredient) {
		addStack(JemiUtil.getStack(typedIngredient.getType(), typedIngredient.getIngredient()));
		return this;
	}

	@Override
	public <I> JemiIngredientAcceptor add(IIngredientType<I> ingredientType, I ingredient) {
		addStack(JemiUtil.getStack(ingredientType, ingredient));
		return this;
	}

	@Override
	public JemiIngredientAcceptor addItemStacks(List<ItemStack> itemStacks) {
		for (ItemStack stack : itemStacks) {
			addStack(EmiStack.of(stack));
		}
		return this;
	}

	private void addStack(EmiStack stack) {
		if (!stack.isEmpty()) {
			stacks.add(stack);
		}
	}

	@Override
	public <I> JemiIngredientAcceptor addIngredients(IIngredientType<I> ingredientType, List<@Nullable I> ingredients) {
		for (I i : ingredients) {
			add(ingredientType, i);
		}
		return this;
	}

	@Override
	@SuppressWarnings("removal")
	public <I> JemiIngredientAcceptor addIngredient(IIngredientType<I> ingredientType, I ingredient) {
		return add(ingredientType, ingredient);
	}

	@Override
	public JemiIngredientAcceptor addIngredientsUnsafe(List<?> ingredients) {
		for (Object o : ingredients) {
			addStack(JemiUtil.getStack(o));
		}
		return this;
	}

	@Override
	@SuppressWarnings("removal")
	public JemiIngredientAcceptor addFluidStack(Fluid fluid) {
		return add(fluid);
	}

	@Override
	@SuppressWarnings("removal")
	public JemiIngredientAcceptor addFluidStack(Fluid fluid, long amount) {
		return add(fluid, amount);
	}

	@Override
	@SuppressWarnings("removal")
	public JemiIngredientAcceptor addFluidStack(Fluid fluid, long amount, DataComponentPatch componentChanges) {
		return add(fluid, amount, componentChanges);
	}

	@Override
	@SuppressWarnings("removal")
	public JemiIngredientAcceptor addTypedIngredients(List<ITypedIngredient<?>> ingredients) {
		for (ITypedIngredient<?> ingredient : ingredients) {
			addStack(JemiUtil.getStack(ingredient));
		}
		return this;
	}

	@Override
	@SuppressWarnings("removal")
	public JemiIngredientAcceptor addOptionalTypedIngredients(List<Optional<ITypedIngredient<?>>> ingredients) {
		for (Optional<ITypedIngredient<?>> ingredient : ingredients) {
			ingredient.ifPresent(value -> addStack(JemiUtil.getStack(value)));
		}
		return this;
	}
}
