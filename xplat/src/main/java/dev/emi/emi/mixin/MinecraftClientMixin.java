package dev.emi.emi.mixin;

import java.util.concurrent.CompletableFuture;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.emi.emi.EmiPort;
import dev.emi.emi.platform.EmiClient;
import dev.emi.emi.recipe.ModestMealsRecipes;
import dev.emi.emi.runtime.EmiClientRecipeFallback;
import dev.emi.emi.runtime.EmiLog;
import dev.emi.emi.runtime.EmiReloadManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

@Mixin(Minecraft.class)
public class MinecraftClientMixin {
	@Shadow
	public ClientLevel level;

	@Inject(at = @At("RETURN"), method = "reloadResourcePacks(ZLnet/minecraft/client/GameLoadCookie;)Ljava/util/concurrent/CompletableFuture;", require = 0)
	private void reloadResources(CallbackInfoReturnable<CompletableFuture<Void>> info) {
		Minecraft client = Minecraft.getInstance();
		info.getReturnValue().thenRunAsync(() -> {
			if (client.level != null && EmiPort.getRecipeMap() != null) {
				EmiReloadManager.reload();
			}
		}, client);
	}

	@Inject(at = @At("TAIL"), method = "tick")
	private void pfemi$clientRecipeFallbackTick(CallbackInfo info) {
		EmiClientRecipeFallback.tick();
		ModestMealsRecipes.tick(level != null);
	}

	@Inject(at = @At("HEAD"), method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V")
	private void disconnect(CallbackInfo info) {
		EmiClientRecipeFallback.reset();
		EmiLog.info("Disconnecting from server, EMI data cleared");
		EmiReloadManager.clear();
		EmiClient.onServer = false;
	}
}
