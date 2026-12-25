package dev.emi.emi.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.config.RecipeBookAction;
import dev.emi.emi.config.SidebarType;
import dev.emi.emi.screen.EmiScreenManager;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;

@Mixin(RecipeBookComponent.class)
public abstract class RecipeBookWidgetMixin {

	@Inject(at = @At("HEAD"), method = "toggleVisibility()V", cancellable = true)
	public void toggleOpen(CallbackInfo info) {
		if (EmiConfig.recipeBookAction == RecipeBookAction.DEFAULT) {
			return;
		} else if (EmiConfig.recipeBookAction == RecipeBookAction.TOGGLE_CRAFTABLES) {
			EmiScreenManager.toggleSidebarType(SidebarType.CRAFTABLES);
		} else if (EmiConfig.recipeBookAction == RecipeBookAction.TOGGLE_VISIBILITY) {
			EmiScreenManager.toggleVisibility(false);
		}
		// isVisible() is inherited from AbstractWidget in 26.4.
		RecipeBookComponent<?> book = (RecipeBookComponent<?>) (Object) this;
		if (book.isVisible()) {
			book.setVisible(false);
		}
		info.cancel();
	}
}
