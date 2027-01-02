package dev.emi.emi.jemi.widget;

import java.util.List;

import com.google.common.collect.Lists;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.TankWidget;
import dev.emi.emi.jemi.impl.JemiRecipeSlot;
import dev.emi.emi.runtime.EmiDrawContext;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.TooltipComponent;

public class JemiTankWidget extends TankWidget {
	public final JemiRecipeSlot slot;

	public JemiTankWidget(JemiRecipeSlot slot, EmiRecipe recipe) {
		super(slot.stack, slot.x - 1, slot.y - 1, slot.tankInfo.width() + 2, slot.tankInfo.height() + 2, Math.max(1, slot.tankInfo.capacity()));
		this.slot = slot;
		slot.widget = this;
		if (slot.getRole() == RecipeIngredientRole.OUTPUT) {
			this.recipeContext(recipe);
		}
		this.drawBack(false);
	}

	@Override
	public EmiIngredient getStack() {
		return slot.getDisplayStack();
	}

	@Override
	public Bounds getBounds() {
		if (!slot.visible) {
			return Bounds.EMPTY;
		}
		Bounds size = super.getBounds();
		int border = 1;
		return new Bounds(slot.x - border, slot.y - border, size.width(), size.height());
	}

	@Override
	public void render(DrawContext raw, int mouseX, int mouseY, float delta) {
		if (!slot.visible) {
			return;
		}
		EmiDrawContext context = EmiDrawContext.wrap(raw);
		if (slot.background != null) {
			slot.background.drawable().draw(context.raw(), slot.x + slot.background.xOff(), slot.y + slot.background.yOff());
		}
		super.render(context.raw(), mouseX, mouseY, delta);
	}

	@Override
	public void drawOverlay(DrawContext raw, int mouseX, int mouseY, float delta) {
		EmiDrawContext context = EmiDrawContext.wrap(raw);
		if (slot.overlay != null) {
			context.push();
			try {
				slot.overlay.drawable().draw(context.raw(), slot.x + slot.overlay.xOff(), slot.y + slot.overlay.yOff());
			} finally {
				context.pop();
			}
		}
		super.drawOverlay(context.raw(), mouseX, mouseY, delta);
	}

	@Override
	public List<TooltipComponent> getTooltip(int mouseX, int mouseY) {
		if (getStack().isEmpty()) {
			return List.of();
		}
		List<TooltipComponent> tooltip = Lists.newArrayList();
		JemiSlotWidget.addTooltip(tooltip, slot, getStack(), JemiSlotWidget.getRenderer(slot));
		addSlotTooltip(tooltip);
		return tooltip;
	}
}
