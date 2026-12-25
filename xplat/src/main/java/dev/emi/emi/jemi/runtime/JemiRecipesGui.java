package dev.emi.emi.jemi.runtime;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.jemi.JemiPlugin;
import dev.emi.emi.jemi.JemiRecipe;
import dev.emi.emi.jemi.JemiUtil;
import dev.emi.emi.screen.RecipeScreen;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public class JemiRecipesGui implements IRecipesGui {

	private final Map<RecipeScreen, List<IFocus<?>>> viewFocuses = new WeakHashMap<>();

	private static Optional<RecipeScreen> current() {
		return Minecraft.getInstance().gui.screen() instanceof RecipeScreen screen
			? Optional.of(screen) : Optional.empty();
	}

	private void remember(Screen previous, List<IFocus<?>> focuses) {
		current().filter(screen -> screen != previous)
			.ifPresent(screen -> viewFocuses.put(screen, List.copyOf(focuses)));
	}

	@Override
	public boolean isOpen() {
		return current().isPresent();
	}

	@Override
	public List<IFocus<?>> getFocuses() {
		var screen = current().orElse(null);
		if (screen == null) {
			return List.of();
		}
		var explicit = viewFocuses.get(screen);
		if (explicit != null) {
			return explicit;
		}
		var role = screen.lookupUses ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT;
		var factory = JemiPlugin.runtime.getJeiHelpers().getFocusFactory();
		List<IFocus<?>> result = new ArrayList<>();
		for (var stack : screen.lookupIngredient.getEmiStacks()) {
			if (!stack.isEmpty()) {
				JemiUtil.getTyped(stack).ifPresent(typed -> result.add(factory.createFocus(role, typed)));
			}
		}
		return List.copyOf(result);
	}

	@Override
	public void show(List<IFocus<?>> focuses) {
		Screen previous = Minecraft.getInstance().gui.screen();
		if (focuses.size() == 1) {
			var focus = focuses.get(0);
			var stack = JemiUtil.getStack(focus.getTypedValue());
			if (!stack.isEmpty()) {
				if (focus.getRole() == RecipeIngredientRole.OUTPUT) {
					EmiApi.displayRecipes(stack);
				} else {
					EmiApi.displayUses(stack);
				}
			}
		} else if (!focuses.isEmpty()) {
			Map<EmiRecipeCategory, List<EmiRecipe>> pages = new LinkedHashMap<>();
			for (var category : EmiApi.getRecipeManager().getCategories()) {
				var jei = JemiPlugin.getJeiCategory(category);
				if (jei != null) {
					addMatches(pages, category, jei, focuses);
				}
			}
			EmiApi.setPages(pages, EmiStack.EMPTY);
		}
		remember(previous, focuses);
	}

	private static <T> void addMatches(Map<EmiRecipeCategory, List<EmiRecipe>> pages,
			EmiRecipeCategory category, IRecipeCategory<T> jei, List<IFocus<?>> focuses) {
		var matches = JemiPlugin.runtime.getRecipeManager().createRecipeLookup(jei.getRecipeType())
			.limitFocus(focuses).get().<EmiRecipe>map(recipe -> new JemiRecipe<>(category, jei, recipe)).toList();
		if (!matches.isEmpty()) {
			pages.put(category, matches);
		}
	}

	private static boolean matches(EmiRecipeCategory category, IRecipeType<?> type) {
		var mapped = JemiPlugin.getJeiCategory(category);
		return mapped == null ? category.getId().equals(type.getUid())
			: mapped.getRecipeType().getUid().equals(type.getUid());
	}

	@Override
	public void showTypes(List<IRecipeType<?>> recipeTypes) {
		Map<EmiRecipeCategory, List<EmiRecipe>> pages = new LinkedHashMap<>();
		var manager = EmiApi.getRecipeManager();
		for (var type : recipeTypes) {
			for (var category : manager.getCategories()) {
				if (matches(category, type)) {
					pages.put(category, manager.getRecipes(category));
				}
			}
		}
		EmiApi.setPages(pages, EmiStack.EMPTY);
	}

	@Override
	public <T> void showRecipes(IRecipeCategory<T> category, List<T> recipes, List<IFocus<?>> focuses) {
		if (recipes.isEmpty()) {
			return;
		}
		for (var emi : EmiApi.getRecipeManager().getCategories()) {
			if (matches(emi, category.getRecipeType())) {
				Screen previous = Minecraft.getInstance().gui.screen();
				var selected = recipes.stream().<EmiRecipe>map(r -> new JemiRecipe<>(emi, category, r)).toList();
				EmiApi.setPages(Map.of(emi, selected), EmiStack.EMPTY);
				remember(previous, focuses);
				return;
			}
		}
	}

	@Override
	public List<IRecipeCategory<?>> getRecipeCategories() {
		List<IRecipeCategory<?>> categories = new ArrayList<>();
		current().ifPresent(screen -> {
			for (var category : screen.getVisibleCategories()) {
				var jei = JemiPlugin.getJeiCategory(category);
				if (jei != null) {
					categories.add(jei);
				}
			}
		});
		return List.copyOf(categories);
	}

	@Override
	public Optional<IRecipeCategory<?>> getSelectedRecipeCategory() {
		return current().filter(screen -> !screen.getVisibleCategories().isEmpty())
			.map(RecipeScreen::getFocusedCategory).map(JemiPlugin::getJeiCategory);
	}

	@Override
	public boolean setRecipeCategory(IRecipeType<?> type) {
		var screen = current().orElse(null);
		if (screen != null) {
			for (var category : screen.getVisibleCategories()) {
				if (matches(category, type)) {
					if (screen.getFocusedCategory() != category) {
						screen.focusCategory(category);
					}
					return screen.getFocusedCategory() == category;
				}
			}
		}
		return false;
	}

	@Override
	public int getPageIndex() {
		return current().map(RecipeScreen::getRecipePageIndex).orElse(-1);
	}

	@Override
	public int getPageCount() {
		return current().map(RecipeScreen::getRecipePageCount).orElse(0);
	}

	private <T> Optional<IRecipeLayoutDrawable<T>> nativeLayout(IRecipeCategory<T> category, EmiRecipe recipe) {
		var holder = recipe.getBackingRecipe();
		var type = category.getRecipeType().getRecipeClass();
		if (holder == null || type == null) {
			return Optional.empty();
		}
		Object candidate = type.isInstance(holder) ? holder : holder.value();
		if (!type.isInstance(candidate)) {
			return Optional.empty();
		}
		T value = type.cast(candidate);
		if (!category.isHandled(value)) {
			return Optional.empty();
		}
		var factory = JemiPlugin.runtime.getJeiHelpers().getFocusFactory();
		return JemiPlugin.runtime.getRecipeManager().createRecipeLayoutDrawable(category, value,
			factory.createFocusGroup(getFocuses()));
	}

	@Override
	public List<IRecipeLayoutDrawable<?>> getVisibleRecipeLayouts() {
		List<IRecipeLayoutDrawable<?>> layouts = new ArrayList<>();
		current().ifPresent(screen -> {
			for (var group : screen.getVisibleGroups()) {
				if (group.recipe == null) {
					continue;
				}
				IRecipeLayoutDrawable<?> layout = null;
				for (var widget : group.widgets) {
					if (widget instanceof JemiRecipe<?>.JemiWidget jei) {
						layout = jei.getLayout();
						break;
					}
				}
				if (layout == null) {
					var category = JemiPlugin.getJeiCategory(group.recipe.getCategory());
					if (category != null) {
						layout = nativeLayout(category, group.recipe).orElse(null);
					}
				}
				if (layout != null) {
					layout.setPosition(group.x(), group.y());
					layouts.add(layout);
				}
			}
		});
		return List.copyOf(layouts);
	}

	@Override
	public <T> Optional<T> getIngredientUnderMouse(IIngredientType<T> ingredientType) {
		Minecraft client = Minecraft.getInstance();
		if (client.gui.screen() instanceof RecipeScreen screen) {
			EmiIngredient stack = screen.getHoveredStack();
			if (!stack.isEmpty()) {
				Optional<ITypedIngredient<?>> opt = JemiUtil.getTyped(stack.getEmiStacks().get(0));
				if (opt.isPresent()) {
					return opt.get().getIngredient(ingredientType);
				}
			}
		}
		return Optional.empty();
	}

	@Override
	public Optional<Screen> getParentScreen() {
		return current().map(screen -> screen.old);
	}
}
