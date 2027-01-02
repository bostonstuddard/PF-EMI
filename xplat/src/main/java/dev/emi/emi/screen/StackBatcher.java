package dev.emi.emi.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderType;
import dev.emi.emi.api.stack.EmiIngredient;

// The GUI renderer submits each ingredient directly on this version.
public final class StackBatcher {
	public static final List<RenderType> EXTRA_RENDER_LAYERS = new ArrayList<>();

	public interface Batchable {
		boolean isSideLit();
		boolean isUnbatchable();
		void setUnbatchable();
	}

	public static boolean isEnabled() {
		return false;
	}

	public boolean isPopulated() {
		return false;
	}

	public void repopulate() {
	}

	public void begin(int x, int y, int z) {
	}

	public void draw() {
	}

	public void render(Batchable item, GuiGraphicsExtractor draw, int x, int y, float delta) {
		if (item instanceof EmiIngredient ingredient) {
			ingredient.render(draw, x, y, delta);
		}
	}

	public void render(EmiIngredient ingredient, GuiGraphicsExtractor draw, int x, int y, float delta) {
		render(ingredient, draw, x, y, delta, ~EmiIngredient.RENDER_AMOUNT);
	}

	public void render(EmiIngredient ingredient, GuiGraphicsExtractor draw, int x, int y, float delta, int flags) {
		ingredient.render(draw, x, y, delta, flags);
	}

	// No per-panel buffers to allocate or reclaim.
	public static final class ClaimedCollection {
		private final StackBatcher renderer = new StackBatcher();

		public StackBatcher claim() {
			return renderer;
		}

		public void unclaim(StackBatcher batcher) {
		}

		public void unclaimAll() {
		}
	}
}
