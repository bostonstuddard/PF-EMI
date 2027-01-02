package dev.emi.emi.jemi.widget;

import java.util.List;

import com.google.common.collect.Lists;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.jemi.JemiStack;
import dev.emi.emi.jemi.impl.JemiRecipeSlot;
import dev.emi.emi.jemi.impl.JemiTooltipBuilder;
import dev.emi.emi.runtime.EmiDrawContext;
import dev.emi.emi.runtime.EmiLog;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.TooltipComponent;

public class JemiSlotWidget extends SlotWidget {
	public final JemiRecipeSlot slot;

	public JemiSlotWidget(JemiRecipeSlot slot, EmiRecipe recipe) {
		super(slot.stack, slot.x - (slot.large ? 5 : 1), slot.y - (slot.large ? 5 : 1));
		this.slot = slot;
		slot.widget = this;
		if (slot.getRole() == RecipeIngredientRole.OUTPUT) {
			this.recipeContext(recipe);
		}
		this.drawBack(slot.defaultBackground);
		IIngredientRenderer<?> renderer = getRenderer(slot);
		if (renderer != null) {
			this.customBackground(null, 0, 0, renderer.getWidth() + 2, renderer.getHeight() + 2);
		} else if (slot.large) {
			this.large(true);
		}
	}

	static IIngredientRenderer<?> getRenderer(JemiRecipeSlot slot) {
		if (slot.renderers == null || slot.renderers.isEmpty()) {
			return null;
		}
		return slot.getDisplayedIngredient().map(typed -> slot.renderers.get(typed.getType()))
			.map(renderer -> renderer.renderer()).orElse(null);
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
		int border = slot.large ? 5 : 1;
		return new Bounds(slot.x - border, slot.y - border, size.width(), size.height());
	}

	@Override
	public void render(DrawContext raw, int mouseX, int mouseY, float delta) {
		if (!slot.visible) {
			return;
		}
		if (slot.background != null) {
			slot.background.drawable().draw(raw, slot.x + slot.background.xOff(), slot.y + slot.background.yOff());
		}
		super.render(raw, mouseX, mouseY, delta);
	}

	@Override
	@SuppressWarnings({"rawtypes", "unchecked"})
	public void drawStack(DrawContext raw, int mouseX, int mouseY, float delta) {
		EmiDrawContext context = EmiDrawContext.wrap(raw);
		ITypedIngredient<?> typed = slot.renderers == null || slot.renderers.isEmpty()
			? null : slot.getDisplayedIngredient().orElse(null);
		if (typed != null && slot.renderers.containsKey(typed.getType())) {
			IIngredientRenderer renderer = slot.renderers.get(typed.getType()).renderer();
			Bounds bounds = getBounds();
			int xOff = bounds.x() + (bounds.width() - 16) / 2 + (16 - renderer.getWidth()) / 2;
			int yOff = bounds.y() + (bounds.height() - 16) / 2 + (16 - renderer.getHeight()) / 2;
			context.push();
			try {
				context.matrices().translate(xOff, yOff);
				renderer.render(context.raw(), typed.getIngredient());
			} finally {
				context.pop();
			}
			return;
		}
		super.drawStack(context.raw(), mouseX, mouseY, delta);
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

	@SuppressWarnings("unchecked")
	public static void addTooltip(List<TooltipComponent> list, JemiRecipeSlot slot, EmiIngredient stack, IIngredientRenderer<?> renderer) {
		if (renderer != null) {
			if (stack.getEmiStacks().size() == 1 && stack.getEmiStacks().get(0) instanceof JemiStack js) {
				js = js.copy();
				js.renderer = renderer;
				stack = js;
			}
		}
		List<TooltipComponent> base = stack.getTooltip();
		if (slot.richTooltipCallback != null) {
			try {
				JemiTooltipBuilder tooltipBuilder = new JemiTooltipBuilder();
				tooltipBuilder.addSlotTitle(stack.getEmiStacks().getFirst().getName(),
						base.isEmpty() ? null : base.getFirst());
				slot.richTooltipCallback.onRichTooltip(slot, tooltipBuilder);
				list.addAll(tooltipBuilder.toClientComponents());
				if (base.size() > 1) {
					list.addAll(base.subList(1, base.size()));
				}
				return;
			} catch (RuntimeException | LinkageError e) {
				EmiLog.error("Error initializing JEI TooltipBuilder", e);
			}
		}
		list.addAll(base);
	}

	@Override
	public List<TooltipComponent> getTooltip(int mouseX, int mouseY) {
		List<TooltipComponent> list = Lists.newArrayList();
		if (getStack().isEmpty()) {
			return List.of();
		}
		addTooltip(list, slot, getStack(), getRenderer(slot));
		addSlotTooltip(list);
		return list;
	}
}
