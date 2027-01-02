package dev.emi.emi.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.emi.emi.runtime.EmiDrawContext;
import dev.emi.emi.screen.EmiScreenManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

@Mixin(GuiGraphicsExtractor.class)
public class DrawContextMixin implements EmiDrawContext.TooltipQueue {
	@Unique
	private List<Runnable> emi$tooltips;

	@Override
	public void emi$deferTooltip(Runnable renderer) {
		if (emi$tooltips == null) {
			emi$tooltips = new ArrayList<>();
		}
		emi$tooltips.add(renderer);
	}

	@Override
	public List<Runnable> emi$takeTooltips() {
		if (emi$tooltips == null) {
			return List.of();
		}
		List<Runnable> pending = emi$tooltips;
		emi$tooltips = null;
		return pending;
	}


	@Inject(at = @At("HEAD"), method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V")
	private void drawItemTooltip(Font font, ItemStack stack, int x, int y, CallbackInfo info) {
		EmiScreenManager.lastStackTooltipRendered = stack;
	}
}
