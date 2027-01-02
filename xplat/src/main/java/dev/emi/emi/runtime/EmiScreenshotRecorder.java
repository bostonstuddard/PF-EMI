package dev.emi.emi.runtime;

import java.io.File;
import java.util.function.Consumer;

import com.mojang.blaze3d.systems.RenderSystem;

import dev.emi.emi.EmiPort;
import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.mixin.accessor.GameRendererAccessor;
import dev.emi.emi.mixin.accessor.MinecraftClientAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

public class EmiScreenshotRecorder {
	private static final String SCREENSHOTS_DIRNAME = "screenshots";

	/**
	 * Saves a screenshot to the game's `screenshots` directory, doing the appropriate setup so that anything rendered in renderer will be captured
	 * and saved.
	 * <p>
	 * <b>Note:</b> the path can have <code>/</code> characters, indicating subdirectories. Java handles these correctly on Windows. The path should
	 * <b>not</b> contain the <code>.png</code> extension, as that will be added after checking for duplicates. If a file with this path already
	 * exists, then path will be suffixed with a <code>_#</code>, before adding the <code>.png</code> extension, where <code>#</code> represents an
	 * increasing number to avoid conflicts.
	 * <p>
	 * <b>Note 2:</b> The width and height parameters are reflected in the viewport when rendering. But the EMI-config
	 * <code>ui.recipe-screenshot-scale</code> value causes the resulting image to be scaled.
	 *
	 * @param path     the path to save the screenshot to, without extension.
	 * @param width    the width of the screenshot, not counting EMI-config scale.
	 * @param height   the height of the screenshot, not counting EMI-config scale.
	 * @param renderer a function to render the things being screenshotted.
	 */
	public static void saveScreenshot(String path, int width, int height, Consumer<DrawContext> renderer) {
		if (!RenderSystem.isOnRenderThread()) {
			MinecraftClient.getInstance().execute(() -> saveScreenshotInner(path, width, height, renderer));
		} else {
			saveScreenshotInner(path, width, height, renderer);
		}
	}

	private static void saveScreenshotInner(String path, int width, int height, Consumer<DrawContext> renderer) {
		MinecraftClient client = MinecraftClient.getInstance();

		int scale = EmiConfig.recipeScreenshotScale > 0 ? EmiConfig.recipeScreenshotScale : EmiPort.getGuiScale(client);
		Framebuffer framebuffer = new SimpleFramebuffer("EMI recipe", width * scale, height * scale, true);
		try {
			renderTo(client, framebuffer, width, height, renderer);
			ScreenshotRecorder.takeScreenshot(framebuffer, image -> {
				framebuffer.delete();
				writeScreenshot(client.runDirectory, path, image,
					message -> client.execute(() -> client.inGameHud.getChatHud().addMessage(message)));
			});
		} catch (RuntimeException | Error failure) {
			framebuffer.delete();
			throw failure;
		}
	}

	private static void renderTo(MinecraftClient client, Framebuffer target, int width, int height, Consumer<DrawContext> renderer) {
		MinecraftClientAccessor accessor = (MinecraftClientAccessor) (Object) client;
		GameRendererAccessor game = (GameRendererAccessor) (Object) accessor.emi$getGameRenderer();
		GuiRenderState guiState = game.emi$getGuiState();
		Framebuffer previous = client.getFramebuffer();
		client.getBufferBuilders().getEntityVertexConsumers().draw();
		RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
			target.getColorAttachment(), 0, target.getDepthAttachment(), 1.0);
		accessor.emi$setFramebuffer(target);
		try {
			guiState.clear();
			DrawContext context = new DrawContext(client, guiState, 0, 0);
			context.getMatrices().scale(client.getWindow().getScaledWidth() / (float) width,
				client.getWindow().getScaledHeight() / (float) height);
			renderer.accept(context);
			context.drawDeferredElements();
			game.emi$getGuiRenderer().render(game.emi$getFogRenderer().getFogBuffer(FogRenderer.FogType.NONE));
			client.getBufferBuilders().getEntityVertexConsumers().draw();
		} finally {
			accessor.emi$setFramebuffer(previous);
			guiState.clear();
		}
	}

	private static void writeScreenshot(File gameDirectory, String suggestedPath, NativeImage nativeImage, Consumer<Text> messageReceiver) {
		File screenshots = new File(gameDirectory, SCREENSHOTS_DIRNAME);
		screenshots.mkdir();

		String filename = getScreenshotFilename(screenshots, suggestedPath);
		File file = new File(screenshots, filename);

		File parent = file.getParentFile();
		if (parent != null) {
			parent.mkdirs();
		}

		Util.getIoWorkerExecutor().execute(() -> {
			try {
				nativeImage.writeTo(file);

				Text text = EmiPort.literal(filename,
					Style.EMPTY.withUnderline(true).withClickEvent(new ClickEvent.OpenFile(file.getAbsolutePath())));
				messageReceiver.accept(EmiPort.translatable("screenshot.success", text));
			} catch (Exception e) {
				EmiLog.error("Failed to write screenshot", e);
				messageReceiver.accept(EmiPort.translatable("screenshot.failure", e.getMessage()));
			} finally {
				nativeImage.close();
			}
		});
	}

	private static String getScreenshotFilename(File directory, String path) {
		int i = 1;
		while ((new File(directory, path + (i == 1 ? "" : "_" + i) + ".png")).exists()) {
			++i;
		}
		return path + (i == 1 ? "" : "_" + i) + ".png";
	}
}
