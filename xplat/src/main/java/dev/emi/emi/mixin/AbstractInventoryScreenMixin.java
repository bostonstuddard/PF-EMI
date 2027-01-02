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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.EffectsInInventory;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

@Mixin(EffectsInInventory.class)
public abstract class AbstractInventoryScreenMixin {
	@Shadow @Final
	private AbstractContainerScreen<?> screen;
	@Shadow @Final
	private Minecraft minecraft;

	@Shadow
	private void extractEffects(GuiGraphicsExtractor draw, Collection<MobEffectInstance> effects,
			int x, int step, int mouseX, int mouseY, int width) {
		throw new AssertionError();
	}

	@Shadow
	private Component getEffectName(MobEffectInstance effect) {
		throw new AssertionError();
	}

	@Shadow
	private int extractBackground(GuiGraphicsExtractor draw, Font font, Component name, Component duration,
			int x, int y, boolean ambient, int width) {
		throw new AssertionError();
	}

	@Shadow
	private void extractText(GuiGraphicsExtractor draw, Component name, Component duration, Font font,
			int x, int y, int width, int step, int mouseX, int mouseY) {
		throw new AssertionError();
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void emi$positionEffects(GuiGraphicsExtractor draw, int mouseX, int mouseY, CallbackInfo ci) {
		EffectLocation location = EmiConfig.effectLocation;
		if (location == EffectLocation.RIGHT) {
			return;
		}
		ci.cancel();
		if (location == EffectLocation.HIDDEN || minecraft.player == null || minecraft.level == null) {
			return;
		}
		Collection<MobEffectInstance> effects = minecraft.player.getActiveEffects();
		if (effects.isEmpty()) {
			return;
		}
		HandledScreenAccessor bounds = (HandledScreenAccessor) screen;
		if (location == EffectLocation.TOP) {
			emi$drawRow(draw, bounds, effects, mouseX, mouseY);
			return;
		}

		int width = location.compressed ? 32 : 120;
		int x = location == EffectLocation.RIGHT_COMPRESSED
			? bounds.getX() + bounds.getBackgroundWidth() + 2 : bounds.getX() - width - 2;
		int step = effects.size() > 5 ? 132 / (effects.size() - 1) : 33;
		extractEffects(draw, effects, x, step, mouseX, mouseY, width);
	}

	@Unique
	private void emi$drawRow(GuiGraphicsExtractor draw, HandledScreenAccessor bounds,
			Collection<MobEffectInstance> effects, int mouseX, int mouseY) {
		int y = bounds.getY() - 34;
		boolean creative = screen instanceof CreativeModeInventoryScreen;
		if (creative || EmiAgnos.isModLoaded("inventorytabs")) {
			y -= creative && EmiAgnos.isForge() ? 50 : 28;
		}
		int count = effects.size();
		int width = count == 1 ? 120 : 32;
		int step = count == 1 ? 0 : Math.clamp((bounds.getBackgroundWidth() - width) / (count - 1), 1, 34);
		int x = bounds.getX() + (bounds.getBackgroundWidth() - width - step * (count - 1)) / 2;
		Font font = screen.getFont();
		float tickRate = minecraft.level.tickRateManager().tickrate();
		for (MobEffectInstance effect : Ordering.natural().sortedCopy(effects)) {
			Component name = getEffectName(effect);
			Component duration = MobEffectUtil.formatDuration(effect, 1.0f, tickRate);
			int actualWidth = extractBackground(draw, font, name, duration, x, y, effect.isAmbient(), width);
			extractText(draw, name, duration, font, x, y, actualWidth, 32, mouseX, mouseY);
			draw.blitSprite(RenderPipelines.GUI_TEXTURED, Gui.getMobEffectSprite(effect.getEffect()), x + 7, y + 7, 18, 18);
			x += step;
		}
	}
}
