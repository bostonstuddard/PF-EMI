package dev.emi.emi.recipe;

import dev.emi.emi.EmiPort;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapelessRecipe;

public class EmiShapelessRecipe extends EmiCraftingRecipe {
	
	private final ShapelessRecipe source;

	Ingredient sourceIngredient(int slot) {
		return source.getClass() == ShapelessRecipe.class ? source.placementInfo().ingredients().get(slot) : null;
	}

	public EmiShapelessRecipe(ShapelessRecipe recipe) {
		super(recipe.placementInfo().ingredients().stream().map(i -> EmiIngredient.of(i)).toList(),
			EmiStack.of(EmiPort.getOutput(recipe)), EmiPort.getId(recipe));
		this.source = recipe;
		EmiShapedRecipe.setRemainders(input, recipe);
	}

	@Override
	public boolean canFit(int width, int height) {
		return input.size() <= width * height;
	}
}
