package dev.emi.emi.runtime;

import java.util.List;

import org.joml.Matrix3x2fStack;

import dev.emi.emi.api.stack.EmiIngredient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

public class EmiDrawContext {
	private final Minecraft client = Minecraft.getInstance();
	private final GuiGraphicsExtractor context;
	private int color = -1;

	private EmiDrawContext(GuiGraphicsExtractor context) {
		this.context = context;
	}

	public static EmiDrawContext wrap(GuiGraphicsExtractor context) {
		return new EmiDrawContext(context);
	}

	public GuiGraphicsExtractor raw() {
		return context;
	}

	public Matrix3x2fStack matrices() {
		return context.pose();
	}

	public void push() {
		matrices().pushMatrix();
	}

	public void pop() {
		matrices().popMatrix();
	}

	public void scale(float x, float y) {
		matrices().scale(x, y);
	}

	public void drawTexture(Identifier texture, int x, int y, int u, int v, int width, int height) {
		drawTexture(texture, x, y, width, height, u, v, width, height, 256, 256);
	}

	public void drawTexture(Identifier texture, int x, int y, float u, float v, int width, int height) {
		drawTexture(texture, x, y, u, v, width, height, 256, 256);
	}

	public void drawTexture(Identifier texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
		context.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, textureWidth, textureHeight, color);
	}

	public void drawTexture(Identifier texture, int x, int y, int width, int height, float u, float v, int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
		context.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, width, height, regionWidth, regionHeight, textureWidth, textureHeight, color);
	}

	public void fill(int x, int y, int width, int height, int color) {
		context.fill(RenderPipelines.GUI, x, y, x + width, y + height, color);
	}

	public void fill(int x, int y, int width, int height) {
		context.fill(RenderPipelines.GUI, x, y, x + width, y + height, color);
	}

	public void drawText(Component text, int x, int y) {
		drawText(text, x, y, -1);
	}

	public void drawText(Component text, int x, int y, int color) {
		context.text(client.font, text, x, y, opaqueColor(color), false);
	}

	public void drawText(FormattedCharSequence text, int x, int y, int color) {
		context.text(client.font, text, x, y, opaqueColor(color), false);
	}

	public void drawTextWithShadow(Component text, int x, int y) {
		drawTextWithShadow(text, x, y, -1);
	}

	public void drawTextWithShadow(Component text, int x, int y, int color) {
		context.text(client.font, text, x, y, opaqueColor(color), true);
	}

	public void drawTextWithShadow(FormattedCharSequence text, int x, int y, int color) {
		context.text(client.font, text, x, y, opaqueColor(color), true);
	}

	public void drawCenteredText(Component text, int x, int y) {
		drawCenteredText(text, x, y, -1);
	}

	public void drawCenteredText(Component text, int x, int y, int color) {
		context.text(client.font, text, x - client.font.width(text) / 2, y, opaqueColor(color), false);
	}

	public void drawCenteredTextWithShadow(Component text, int x, int y) {
		drawCenteredTextWithShadow(text, x, y, -1);
	}

	public void drawCenteredTextWithShadow(Component text, int x, int y, int color) {
		context.centeredText(client.font, text.getVisualOrderText(), x, y, opaqueColor(color));
	}

	private static int opaqueColor(int color) {
		return (color & 0xFF000000) == 0 ? color | 0xFF000000 : color;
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

	@Deprecated
	public void setOverlay(boolean overlay) {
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
		stack.render(raw(), x, y, client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
	}

	public void drawStack(EmiIngredient stack, int x, int y, int flags) {
		drawStack(stack, x, y, client.getDeltaTracker().getGameTimeDeltaPartialTick(false), flags);
	}

	public void drawStack(EmiIngredient stack, int x, int y, float delta, int flags) {
		stack.render(raw(), x, y, delta, flags);
	}

	public void deferTooltip(Runnable renderer) {
		((TooltipQueue) (Object) context).emi$deferTooltip(renderer);
	}

	public void flushDeferredTooltips() {
		List<Runnable> pending = ((TooltipQueue) (Object) context).emi$takeTooltips();
		if (!pending.isEmpty()) {
			context.nextStratum();
			for (Runnable renderer : pending) {
				renderer.run();
			}
		}
	}

	public interface TooltipQueue {
		void emi$deferTooltip(Runnable renderer);

		List<Runnable> emi$takeTooltips();
	}
}
