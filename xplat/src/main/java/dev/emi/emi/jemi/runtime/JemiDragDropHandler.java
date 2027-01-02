package dev.emi.emi.jemi.runtime;

import java.util.Optional;

import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.jemi.JemiPlugin;
import dev.emi.emi.jemi.JemiUtil;
import dev.emi.emi.runtime.EmiDrawContext;
import dev.emi.emi.runtime.EmiLog;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.Rect2i;

public class JemiDragDropHandler implements EmiDragDropHandler<Screen> {

	@Override
	public boolean dropStack(Screen screen, EmiIngredient stack, int x, int y) {
		try {
			return ingredient(stack).map(value -> drop(screen, value, x, y)).orElse(false);
		} catch (RuntimeException | LinkageError e) {
			EmiLog.error("Could not drop a JEI ingredient", e);
			return false;
		}
	}

	@Override
	public void render(Screen screen, EmiIngredient stack, DrawContext draw, int mouseX, int mouseY, float delta) {
		try {
			ingredient(stack).ifPresent(value -> highlight(screen, value, EmiDrawContext.wrap(draw)));
		} catch (RuntimeException | LinkageError e) {
			EmiLog.error("Could not draw JEI drop targets", e);
		}
	}

	private static Optional<ITypedIngredient<?>> ingredient(EmiIngredient stack) {
		if (JemiPlugin.runtime == null || stack.getEmiStacks().isEmpty()) {
			return Optional.empty();
		}
		return JemiUtil.getTyped(stack.getEmiStacks().getFirst());
	}

	private static <T> boolean drop(Screen screen, ITypedIngredient<T> ingredient, int x, int y) {
		for (IGhostIngredientHandler<Screen> handler : JemiPlugin.runtime.getScreenHelper().getGhostIngredientHandlers(screen)) {
			for (IGhostIngredientHandler.Target<T> target : handler.getTargetsTyped(screen, ingredient, false)) {
				if (target.getArea().contains(x, y)) {
					target.accept(ingredient.getIngredient());
					handler.onComplete();
					return true;
				}
			}
		}
		return false;
	}

	private static <T> void highlight(Screen screen, ITypedIngredient<T> ingredient, EmiDrawContext context) {
		for (IGhostIngredientHandler<Screen> handler : JemiPlugin.runtime.getScreenHelper().getGhostIngredientHandlers(screen)) {
			for (IGhostIngredientHandler.Target<T> target : handler.getTargetsTyped(screen, ingredient, false)) {
				Rect2i area = target.getArea();
				context.fill(area.getX(), area.getY(), area.getWidth(), area.getHeight(), 0x8822BB33);
			}
		}
	}
}
