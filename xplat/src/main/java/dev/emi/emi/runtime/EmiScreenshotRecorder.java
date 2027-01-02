package dev.emi.emi.runtime;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;

import dev.emi.emi.EmiPort;
import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.mixin.accessor.RenderTargetAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Util;

public class EmiScreenshotRecorder {
	public static void saveScreenshot(String path, int width, int height, Runnable renderer) {
		saveScreenshot(path, width, height, context -> renderer.run());
	}

	public static void saveScreenshot(String path, int width, int height, Consumer<GuiGraphicsExtractor> renderer) {
		Minecraft client = Minecraft.getInstance();
		if (RenderSystem.isOnRenderThread()) {
			capture(client, path, width, height, renderer);
		} else {
			client.execute(() -> capture(client, path, width, height, renderer));
		}
	}

	private static void capture(Minecraft client, String path, int width, int height, Consumer<GuiGraphicsExtractor> renderer) {
		int scale = EmiConfig.recipeScreenshotScale > 0 ? EmiConfig.recipeScreenshotScale : EmiPort.getGuiScale(client);
		RenderTarget target = new TextureTarget("EMI recipe", width * scale, height * scale, true);
		try {
			renderTo(client, target, scale, renderer);
			Screenshot.takeScreenshot(target, image -> {
				target.destroyBuffers();
				Util.ioPool().execute(() -> writeScreenshot(client, path, image));
			});
		} catch (RuntimeException | Error failure) {
			target.destroyBuffers();
			throw failure;
		}
	}

	private static void renderTo(Minecraft client, RenderTarget target, int scale, Consumer<GuiGraphicsExtractor> renderer) {
		RenderTargetAccessor accessor = (RenderTargetAccessor) (Object) client;
		RenderTarget previous = client.getMainRenderTarget();
		WindowRenderState window = client.gameRenderer.getGameRenderState().windowRenderState;
		int width = window.width;
		int height = window.height;
		int guiScale = window.guiScale;
		GuiRenderState state = new GuiRenderState();
		RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
			target.getColorTexture(), 0, target.getDepthTexture(), 1.0);
		RenderSystem.backupProjectionMatrix();
		try (GuiRenderer gui = new GuiRenderer(state, client.renderBuffers().bufferSource(), client.gameRenderer.getSubmitNodeStorage(),
				client.gameRenderer.getFeatureRenderDispatcher(), List.of());
				FogRenderer fog = new FogRenderer()) {
			// GuiRenderer reads its projection dimensions from the current window state.
			accessor.emi$setMainRenderTarget(target);
			window.width = target.width;
			window.height = target.height;
			window.guiScale = scale;
			GuiGraphicsExtractor context = new GuiGraphicsExtractor(client, state, -1, -1);
			renderer.accept(context);
			context.extractDeferredElements(-1, -1, 0);
			gui.render(fog.getBuffer(FogRenderer.FogMode.NONE));
		} finally {
			accessor.emi$setMainRenderTarget(previous);
			window.width = width;
			window.height = height;
			window.guiScale = guiScale;
			RenderSystem.restoreProjectionMatrix();
		}
	}

	private static void writeScreenshot(Minecraft client, String path, NativeImage image) {
		Component message;
		try (image) {
			Path directory = client.gameDirectory.toPath().resolve("screenshots").toAbsolutePath().normalize();
			Path file = reserveFile(directory, path);
			try {
				image.writeToFile(file.toFile());
			} catch (IOException | RuntimeException e) {
				Files.deleteIfExists(file);
				throw e;
			}
			Component link = EmiPort.literal(directory.relativize(file).toString(),
				Style.EMPTY.withUnderlined(true).withClickEvent(new ClickEvent.OpenFile(file.toFile())));
			message = EmiPort.translatable("screenshot.success", link);
		} catch (IOException | RuntimeException e) {
			EmiLog.error("Failed to write screenshot", e);
			message = EmiPort.translatable("screenshot.failure", e.getMessage());
		}
		sendMessage(client, message);
	}

	private static Path reserveFile(Path directory, String path) throws IOException {
		Path base = directory.resolve(path).normalize();
		if (!base.startsWith(directory) || base.equals(directory)) {
			throw new IOException("Invalid screenshot path");
		}
		Files.createDirectories(base.getParent());
		for (int i = 1; ; i++) {
			String suffix = i == 1 ? ".png" : "_" + i + ".png";
			try {
				return Files.createFile(base.resolveSibling(base.getFileName() + suffix));
			} catch (FileAlreadyExistsException e) {
				// Another capture may still be writing the previous image.
			}
		}
	}

	private static void sendMessage(Minecraft client, Component message) {
		client.execute(() -> client.gui.getChat().addClientSystemMessage(message));
	}
}
