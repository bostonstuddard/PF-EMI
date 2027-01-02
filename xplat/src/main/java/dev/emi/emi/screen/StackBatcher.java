package dev.emi.emi.screen;

import java.util.ArrayList;
import java.util.List;

import dev.emi.emi.api.stack.EmiIngredient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumerProvider;

// The GUI renderer submits each ingredient directly on this version.
public class StackBatcher {
	public static final List<RenderLayer> EXTRA_RENDER_LAYERS = new ArrayList<>();

	public void bake(RenderLayer layer, BufferBuilder builder) {
	}

	public interface Batchable {
		boolean isSideLit();
		boolean isUnbatchable();
		void setUnbatchable();
		void renderForBatch(VertexConsumerProvider vcp, DrawContext draw, int x, int y, int z, float delta);
	}

	public static boolean isEnabled() {
		return false;
	}

	public StackBatcher() {
	}

	public boolean isPopulated() {
		return true;
	}

	public void repopulate() {
	}

	public void begin(int x, int y, int z) {
	}

	public void render(Batchable batchable, DrawContext draw, int x, int y, float delta) {
		if (batchable instanceof EmiIngredient ingredient) {
			ingredient.render(draw, x, y, delta, -1);
		}
	}

	public void render(EmiIngredient stack, DrawContext draw, int x, int y, float delta) {
		render(stack, draw, x, y, delta, ~EmiIngredient.RENDER_AMOUNT);
	}

	public void render(EmiIngredient stack, DrawContext draw, int x, int y, float delta, int flags) {
		stack.render(draw, x, y, delta, flags);
	}

	public void draw() {
	}

	// No per-panel buffers to allocate or reclaim.
	public static class ClaimedCollection {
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
