package dev.emi.emi.mixin;

import java.util.concurrent.CompletableFuture;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.emi.emi.platform.EmiClient;
import dev.emi.emi.registry.EmiSyncedRecipes;
import dev.emi.emi.runtime.EmiLog;
import dev.emi.emi.runtime.EmiReloadManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
	@Inject(at = @At("RETURN"), method = "reloadResources(ZLnet/minecraft/client/MinecraftClient$LoadingContext;)Ljava/util/concurrent/CompletableFuture;")
	private void reloadResources(CallbackInfoReturnable<CompletableFuture<Void>> info) {
		MinecraftClient client = MinecraftClient.getInstance();
		info.getReturnValue().thenRunAsync(() -> {
			if (client.world != null && client.world.getRecipeManager() != null) {
				EmiReloadManager.reload();
			}
		}, client);
	}

	@Inject(at = @At("HEAD"), method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;Z)V")
	private void disconnect(Screen disconnectionScreen, boolean transferring, CallbackInfo info) {
		EmiLog.info("Disconnecting from server, EMI data cleared");
		EmiSyncedRecipes.clear();
		EmiReloadManager.clear();
		EmiClient.onServer = false;
	}
}
