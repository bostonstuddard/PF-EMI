package dev.emi.emi.jemi;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.platform.EmiAgnos;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.fluid.Fluid;
import net.minecraft.item.ItemStack;

public class JemiUtil {
	public static EmiIngredient getIngredient(List<ITypedIngredient<?>> ingredients) {
		return EmiIngredient.of(ingredients.stream().map(JemiUtil::getStack).filter(stack -> !stack.isEmpty()).toList());
	}

	public static EmiStack getStack(Object ingredient) {
		if (ingredient == null) {
			return EmiStack.EMPTY;
		}
		return JemiPlugin.runtime.getIngredientManager().getIngredientTypeChecked(ingredient)
			.map(type -> getStack(type, ingredient)).orElse(EmiStack.EMPTY);
	}

	public static EmiStack getStack(ITypedIngredient<?> ingredient) {
		return getStack(ingredient.getType(), ingredient.getIngredient());
	}

	public static <T> EmiStack getStack(IIngredientType<T> type, Object ingredient) {
		if (!type.getIngredientClass().isInstance(ingredient)) {
			return EmiStack.EMPTY;
		}
		if (type == VanillaTypes.ITEM_STACK) {
			return EmiStack.of((ItemStack) ingredient);
		}
		if (type == getFluidType()) {
			return EmiAgnos.createFluidStack(ingredient);
		}
		IIngredientManager manager = JemiPlugin.runtime.getIngredientManager();
		IIngredientHelper<T> helper = manager.getIngredientHelper(type);
		T value = type.getIngredientClass().cast(ingredient);
		return helper.isValidIngredient(value)
			? new JemiStack<>(type, helper, manager.getIngredientRenderer(type), value) : EmiStack.EMPTY;
	}

	public static Optional<ITypedIngredient<?>> getTyped(EmiStack stack) {
		if (stack.isEmpty()) {
			return Optional.empty();
		}
		if (stack instanceof JemiStack<?> custom) {
			return typedStack(custom);
		}
		if (stack.getKey() instanceof Fluid fluid) {
			return typedFluid(getFluidHelper(), fluid, stack);
		}
		return typed(VanillaTypes.ITEM_STACK, stack.getItemStack());
	}

	private static <T> Optional<ITypedIngredient<?>> typedStack(JemiStack<T> stack) {
		// Multiple plugins can register different types backed by the same Java class.
		return typed(stack.getJeiType(), stack.ingredient);
	}

	private static <T> Optional<ITypedIngredient<?>> typedFluid(IPlatformFluidHelper<T> helper, Fluid fluid, EmiStack stack) {
		long amount = stack.getAmount() == 0 ? helper.bucketVolume() : stack.getAmount();
		T value = helper.create(fluid.getRegistryEntry(), amount, stack.getComponentChanges());
		return typed(helper.getFluidIngredientType(), value);
	}

	private static <T> Optional<ITypedIngredient<?>> typed(IIngredientType<T> type, T ingredient) {
		return JemiPlugin.runtime.getIngredientManager().createTypedIngredient(type, ingredient, false)
			.map(value -> value);
	}

	public static IPlatformFluidHelper<?> getFluidHelper() {
		return JemiPlugin.runtime.getJeiHelpers().getPlatformFluidHelper();
	}

	public static IIngredientType<?> getFluidType() {
		return getFluidHelper().getFluidIngredientType();
	}

	public static Set<String> getHandledMods() {
		return Set.copyOf(EmiAgnos.getModsWithPlugins());
	}
}
