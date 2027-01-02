package dev.emi.emi.jemi.impl;

import java.util.List;

import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;

public class JemiRecipeSlotsView implements IRecipeSlotsView {
	private final List<IRecipeSlotView> slots;

	public JemiRecipeSlotsView(List<JemiRecipeSlot> slots) {
		this.slots = List.copyOf(slots);
	}

	@Override
	public List<IRecipeSlotView> getSlotViews() {
		return slots;
	}
}
