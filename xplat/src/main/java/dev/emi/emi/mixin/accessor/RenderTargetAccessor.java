package dev.emi.emi.mixin.accessor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import com.mojang.blaze3d.pipeline.RenderTarget;

import net.minecraft.client.renderer.GameRenderer;

@Mixin(GameRenderer.class)
public interface RenderTargetAccessor {
	@Mutable
	@Accessor("mainRenderTarget")
	void emi$setMainRenderTarget(RenderTarget target);
}
