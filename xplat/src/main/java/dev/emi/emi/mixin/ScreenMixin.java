package dev.emi.emi.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.emi.emi.screen.EmiScreenManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;

@Mixin(Screen.class)
public class ScreenMixin {

	@Inject(method = {"init(II)V", "resize(II)V"}, at = @At("RETURN"))
	private void emi$addWidgets(int width, int height, CallbackInfo info) {
		if ((Object) this instanceof HandledScreen<?> screen && MinecraftClient.getInstance().currentScreen == screen) {
			EmiScreenManager.addWidgets(screen);
		}
	}
}
