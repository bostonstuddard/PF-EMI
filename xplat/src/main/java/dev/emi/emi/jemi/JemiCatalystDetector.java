package dev.emi.emi.jemi;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.world.item.crafting.RecipeHolder;

/** Resolve the optional AE2 API only when JEI supplies an Inscriber recipe. */
public final class JemiCatalystDetector {
	private JemiCatalystDetector() {
	}

	private static final String INSCRIBER = "appeng.recipes.handlers.InscriberRecipe";
	private static final Set<String> PRESSES = Set.of("top", "bottom");

	// Cache the accessor per loaded class, never the mode of a particular recipe.
	private static final ClassValue<Predicate<Object>> REUSES_PRESSES = new ClassValue<>() {
		@Override
		protected Predicate<Object> computeValue(Class<?> type) {
			try {
				Method mode = type.getMethod("getProcessType");
				if (mode.getReturnType().isEnum() && !Modifier.isStatic(mode.getModifiers())) {
					return recipe -> isInscribing(mode, recipe);
				}
			} catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
				// An incompatible AE2 version should retain JEI's declared inputs.
			}
			return ignored -> false;
		}
	};

	private static boolean isInscribing(Method mode, Object recipe) {
		try {
			return mode.invoke(recipe) instanceof Enum<?> value && "INSCRIBE".equals(value.name());
		} catch (IllegalAccessException | LinkageError unavailable) {
			return false;
		} catch (InvocationTargetException failure) {
			if (failure.getCause() instanceof Error error && !(error instanceof LinkageError)) {
				throw error;
			}
			return false;
		}
	}

	public static Set<String> detectCatalystSlotNames(Object candidate) {
		Object recipe = candidate instanceof RecipeHolder<?> holder ? holder.value() : candidate;
		if (recipe == null || !INSCRIBER.equals(recipe.getClass().getName())) {
			return Set.of();
		}
		return REUSES_PRESSES.get(recipe.getClass()).test(recipe) ? PRESSES : Set.of();
	}
}
