package dev.emi.emi.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.platform.EmiAgnos;
import dev.emi.emi.runtime.EmiSidebars;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.RecipeInputInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.screen.slot.CraftingResultSlot;
import net.minecraft.world.World;

@Mixin(CraftingResultSlot.class)
public class CraftingResultSlotMixin {
	@Shadow @Final
	private RecipeInputInventory input;
	@Shadow @Final
	private PlayerEntity player;
	
	@Inject(at = @At("HEAD"), method = "onCrafted(Lnet/minecraft/item/ItemStack;)V")
	private void onCrafted(ItemStack stack, CallbackInfo info) {
		World world = player.getEntityWorld();
		if (!world.isClient()) {
			return;
		}
		CraftingRecipeInput grid = input.createPositionedRecipeInput().input();
		EmiAgnos.getFirstMatchRecipe(world.getRecipeManager(), RecipeType.CRAFTING, grid, world)
			.map(entry -> EmiApi.getRecipeManager().getRecipe(entry.id().getValue()))
			.ifPresent(EmiSidebars::craft);
	}
}
