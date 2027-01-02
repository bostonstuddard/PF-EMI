package dev.emi.emi.jemi.impl;

import java.util.Collection;
import java.util.List;

import com.google.common.collect.Lists;

import dev.emi.emi.jemi.JemiPlugin;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;

public class JemiRecipeLayoutBuilder implements IRecipeLayoutBuilder {
	public final List<JemiIngredientAcceptor> ingredients = Lists.newArrayList();
	public final List<JemiRecipeSlotBuilder> slots = Lists.newArrayList();
	public boolean shapeless = false;

	public static <T> JemiRecipeLayoutBuilder create(IRecipeCategory<T> category, T recipe) {
		JemiRecipeLayoutBuilder layout = new JemiRecipeLayoutBuilder();
		category.setRecipe(layout, recipe, JemiPlugin.runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup());
		for (JemiRecipeSlotBuilder slot : layout.slots) {
			slot.acceptor.coerceStacks(slot.richTooltipCallback, slot.renderers);
		}
		return layout;
	}

	@Override
	public IRecipeSlotBuilder addSlot(RecipeIngredientRole role) {
		return addSlot(role, 0, 0);
	}

	@Override
	public IRecipeSlotBuilder addSlot(RecipeIngredientRole recipeIngredientRole, int x, int y) {
		JemiRecipeSlotBuilder builder = new JemiRecipeSlotBuilder(recipeIngredientRole, x, y);
		ingredients.add(builder.acceptor);
		slots.add(builder);
		return builder;
	}

	@Override
	public IIngredientAcceptor<?> addInvisibleIngredients(RecipeIngredientRole recipeIngredientRole) {
		JemiIngredientAcceptor acceptor = new JemiIngredientAcceptor(recipeIngredientRole);
		ingredients.add(acceptor);
		return acceptor;
	}

	@Override
	public void moveRecipeTransferButton(int posX, int posY) {
	}

	@Override
	public void setShapeless() {
		shapeless = true;
	}

	@Override
	public void setShapeless(int posX, int posY) {
		shapeless = true;
	}

	@Override
	public void createFocusLink(IIngredientAcceptor<?>... slots) {
		createFocusLink(List.of(slots));
	}

	@Override
	public void createFocusLink(Collection<? extends IIngredientAcceptor<?>> slots) {
		// This layout indexes every variant with JEI's empty focus group.
	}
}
