package dev.emi.emi.mixin;

import java.util.Collection;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.google.common.collect.Ordering;

import dev.emi.emi.config.EffectLocation;
import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.mixin.accessor.HandledScreenAccessor;
import dev.emi.emi.platform.EmiAgnos;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.StatusEffectsDisplay;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.text.Text;

@Mixin(StatusEffectsDisplay.class)
public abstract class StatusEffectsDisplayMixin {
	@Shadow @Final
	private HandledScreen<?> parent;
	@Shadow @Final
	private MinecraftClient client;

	@Shadow
	private void drawStatusEffects(DrawContext draw, Collection<StatusEffectInstance> effects,
			int x, int step, int mouseX, int mouseY, int width) {
		throw new AssertionError();
	}

	@Shadow
	private Text getStatusEffectDescription(StatusEffectInstance effect) {
		throw new AssertionError();
	}

	@Shadow
	private int drawStatusEffectBackgrounds(DrawContext draw, TextRenderer font, Text name, Text duration,
			int x, int y, boolean ambient, int width) {
		throw new AssertionError();
	}

	@Shadow
	private void drawTexts(DrawContext draw, Text name, Text duration, TextRenderer font,
			int x, int y, int width, int step, int mouseX, int mouseY) {
		throw new AssertionError();
	}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void emi$positionEffects(DrawContext draw, int mouseX, int mouseY, CallbackInfo ci) {
		EffectLocation location = EmiConfig.effectLocation;
		if (location == EffectLocation.RIGHT) {
			return;
		}
		ci.cancel();
		if (location == EffectLocation.HIDDEN || client.player == null || client.world == null) {
			return;
		}
		Collection<StatusEffectInstance> effects = client.player.getStatusEffects();
		if (effects.isEmpty()) {
			return;
		}
		HandledScreenAccessor bounds = (HandledScreenAccessor) parent;
		if (location == EffectLocation.TOP) {
			emi$drawRow(draw, bounds, effects, mouseX, mouseY);
			return;
		}

		int width = location.compressed ? 32 : 120;
		int x = location == EffectLocation.RIGHT_COMPRESSED
			? bounds.getX() + bounds.getBackgroundWidth() + 2 : bounds.getX() - width - 2;
		int step = effects.size() > 5 ? 132 / (effects.size() - 1) : 33;
		drawStatusEffects(draw, effects, x, step, mouseX, mouseY, width);
	}

	@Unique
	private void emi$drawRow(DrawContext draw, HandledScreenAccessor bounds,
			Collection<StatusEffectInstance> effects, int mouseX, int mouseY) {
		int y = bounds.getY() - 34;
		boolean creative = parent instanceof CreativeInventoryScreen;
		if (creative || EmiAgnos.isModLoaded("inventorytabs")) {
			y -= creative && EmiAgnos.isForge() ? 50 : 28;
		}
		int count = effects.size();
		int width = count == 1 ? 120 : 32;
		int step = count == 1 ? 0 : Math.clamp((bounds.getBackgroundWidth() - width) / (count - 1), 1, 34);
		int x = bounds.getX() + (bounds.getBackgroundWidth() - width - step * (count - 1)) / 2;
		TextRenderer font = parent.getTextRenderer();
		float tickRate = client.world.getTickManager().getTickRate();
		for (StatusEffectInstance effect : Ordering.natural().sortedCopy(effects)) {
			Text name = getStatusEffectDescription(effect);
			Text duration = StatusEffectUtil.getDurationText(effect, 1.0f, tickRate);
			int actualWidth = drawStatusEffectBackgrounds(draw, font, name, duration, x, y, effect.isAmbient(), width);
			drawTexts(draw, name, duration, font, x, y, actualWidth, 32, mouseX, mouseY);
			draw.drawGuiTexture(RenderPipelines.GUI_TEXTURED, InGameHud.getEffectTexture(effect.getEffectType()), x + 7, y + 7, 18, 18);
			x += step;
		}
	}
}
