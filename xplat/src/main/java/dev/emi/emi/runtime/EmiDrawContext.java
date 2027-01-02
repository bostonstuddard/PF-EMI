package dev.emi.emi.runtime;

import org.joml.Matrix3x2fStack;

import dev.emi.emi.api.stack.EmiIngredient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class EmiDrawContext {
	private final MinecraftClient client = MinecraftClient.getInstance();
	private final DrawContext context;
	private int color = -1;
	private final GuiMatrices matrices;

	private EmiDrawContext(DrawContext context) {
		this.context = context;
		this.matrices = new GuiMatrices(context);
	}

	public static EmiDrawContext wrap(DrawContext context) {
		return new EmiDrawContext(context);
	}

	public DrawContext raw() {
		return context;
	}

	/**
	 * Compatibility adapter for EMI's pre-1.21.6 GUI matrix calls.
	 *
	 * <p>Minecraft 1.21.6 changed DrawContext from a 4x4 MatrixStack to a 2D
	 * Matrix3x2fStack. XY transforms still map directly. Positive Z translations
	 * used by EMI for GUI ordering are represented by a new root layer instead.</p>
	 */
	public GuiMatrices matrices() {
		return matrices;
	}

	public void push() {
		matrices.push();
	}

	public void pop() {
		matrices.pop();
	}

	public void newLayer() {
		context.createNewRootLayer();
	}

	public void drawTexture(Identifier texture, int x, int y, int u, int v, int width, int height) {
		drawTexture(texture, x, y, width, height, u, v, width, height, 256, 256);
	}

	public void drawTexture(Identifier texture, int x, int y, int z, float u, float v, int width, int height) {
		drawTexture(texture, x, y, z, u, v, width, height, 256, 256);
	}

	public void drawTexture(Identifier texture, int x, int y, int z, float u, float v, int width, int height, int textureWidth, int textureHeight) {
		if (z > 0) {
			context.createNewRootLayer();
		}
		context.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, textureWidth, textureHeight, color);
	}

	public void drawTexture(Identifier texture, int x, int y, int width, int height, float u, float v, int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
		context.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, regionWidth, regionHeight,
			textureWidth, textureHeight, color);
	}

	public void fill(int x, int y, int width, int height, int color) {
		context.fill(x, y, x + width, y + height, color);
	}

	private static int opaqueTextColor(int color) {
		return (color & 0xFF000000) == 0 ? color | 0xFF000000 : color;
	}

	public void drawText(Text text, int x, int y) {
		drawText(text, x, y, -1);
	}

	public void drawText(Text text, int x, int y, int color) {
		context.drawText(client.textRenderer, text, x, y, opaqueTextColor(color), false);
	}

	public void drawText(OrderedText text, int x, int y, int color) {
		context.drawText(client.textRenderer, text, x, y, opaqueTextColor(color), false);
	}

	public void drawTextWithShadow(Text text, int x, int y) {
		drawTextWithShadow(text, x, y, -1);
	}

	public void drawTextWithShadow(Text text, int x, int y, int color) {
		context.drawText(client.textRenderer, text, x, y, opaqueTextColor(color), true);
	}

	public void drawTextWithShadow(OrderedText text, int x, int y, int color) {
		context.drawText(client.textRenderer, text, x, y, opaqueTextColor(color), true);
	}

	public void drawCenteredText(Text text, int x, int y) {
		drawCenteredText(text, x, y, -1);
	}

	public void drawCenteredText(Text text, int x, int y, int color) {
		context.drawText(client.textRenderer, text, x - client.textRenderer.getWidth(text) / 2, y, opaqueTextColor(color), false);
	}

	public void drawCenteredTextWithShadow(Text text, int x, int y) {
		drawCenteredTextWithShadow(text, x, y, -1);
	}

	public void drawCenteredTextWithShadow(Text text, int x, int y, int color) {
		context.drawCenteredTextWithShadow(client.textRenderer, text.asOrderedText(), x, y, opaqueTextColor(color));
	}

	// Retain the old entry points for compiled plugins. GUI pipelines own depth and blending.
	@Deprecated
	public void enableDepthTest() {
	}

	@Deprecated
	public void disableDepthTest() {
	}

	@Deprecated
	public void enableBlend() {
	}

	@Deprecated
	public void disableBlend() {
	}

	public void resetColor() {
		color = -1;
	}

	public void setColor(float r, float g, float b) {
		setColor(r, g, b, 1f);
	}

	public void setColor(float r, float g, float b, float a) {
		color = channel(a) << 24 | channel(r) << 16 | channel(g) << 8 | channel(b);
	}

	private static int channel(float value) {
		return Math.clamp(Math.round(value * 255f), 0, 255);
	}

	public int getColor() {
		return color;
	}

	public void drawStack(EmiIngredient stack, int x, int y) {
		stack.render(raw(), x, y, client.getRenderTickCounter().getTickProgress(false));
	}

	public void drawStack(EmiIngredient stack, int x, int y, int flags) {
		drawStack(stack, x, y, client.getRenderTickCounter().getTickProgress(false), flags);
	}

	public void drawStack(EmiIngredient stack, int x, int y, float delta, int flags) {
		stack.render(raw(), x, y, delta, flags);
	}

	public static final class GuiMatrices {
		private final DrawContext context;

		private GuiMatrices(DrawContext context) {
			this.context = context;
		}

		public Matrix3x2fStack raw() {
			return context.getMatrices();
		}

		public void push() {
			raw().pushMatrix();
		}

		public void pop() {
			raw().popMatrix();
		}

		public void translate(double x, double y, double z) {
			raw().translate((float) x, (float) y);
			if (z > 0) {
				context.createNewRootLayer();
			}
		}

		public void scale(float x, float y, float z) {
			raw().scale(x, y);
		}

		public void scale(double x, double y, double z) {
			raw().scale((float) x, (float) y);
		}

		public void rotate(float radians) {
			raw().rotate(radians);
		}
	}
}
