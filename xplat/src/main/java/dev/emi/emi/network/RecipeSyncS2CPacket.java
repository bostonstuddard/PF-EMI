package dev.emi.emi.network;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import dev.emi.emi.registry.EmiSyncedRecipes;
import dev.emi.emi.runtime.EmiLog;
import dev.emi.emi.runtime.EmiReloadManager;
import io.netty.buffer.Unpooled;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.registry.RegistryKey;

public final class RecipeSyncS2CPacket implements EmiPacket {
	private static final PacketCodec<RegistryByteBuf, RegistryKey<Recipe<?>>> RECIPE_KEY_CODEC =
		PacketCodecs.registryCodec(Recipe.KEY_CODEC);
	private static final PacketCodec<RegistryByteBuf, Recipe<?>> RECIPE_CODEC =
		PacketCodecs.registryCodec(Recipe.CODEC);

	private final List<RecipeEntry<?>> recipes;

	public RecipeSyncS2CPacket(Collection<RecipeEntry<?>> recipes) {
		this.recipes = List.copyOf(recipes);
	}

	public RecipeSyncS2CPacket(RegistryByteBuf buf) {
		int size = buf.readVarInt();
		if (size < 0 || size > buf.readableBytes()) {
			throw new IllegalArgumentException("Invalid recipe count: " + size);
		}
		List<RecipeEntry<?>> recipes = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			RegistryKey<Recipe<?>> id = RECIPE_KEY_CODEC.decode(buf);
			Recipe<?> recipe = RECIPE_CODEC.decode(buf);
			recipes.add(new RecipeEntry<>(id, recipe));
		}
		this.recipes = List.copyOf(recipes);
	}

	@Override
	public void write(RegistryByteBuf buf) {
		// The wire format starts with the number of successful entries.
		RegistryByteBuf payload = new RegistryByteBuf(Unpooled.buffer(), buf.getRegistryManager());
		int count = 0;
		boolean loggedFailure = false;
		try {
			for (RecipeEntry<?> entry : recipes) {
				int start = payload.writerIndex();
				try {
					RECIPE_KEY_CODEC.encode(payload, entry.id());
					RECIPE_CODEC.encode(payload, entry.value());
					count++;
				} catch (RuntimeException e) {
					payload.writerIndex(start);
					if (!loggedFailure) {
						loggedFailure = true;
						EmiLog.error("Failed to encode " + entry.id().getValue(), e);
					}
				}
			}
			buf.writeVarInt(count);
			buf.writeBytes(payload);
		} finally {
			payload.release();
		}
		if (count != recipes.size()) {
			EmiLog.warn("Skipped " + (recipes.size() - count) + " recipes during synchronization");
		}
	}

	@Override
	public void apply(PlayerEntity player) {
		EmiSyncedRecipes.setRecipes(recipes);
		EmiReloadManager.reloadRecipes();
	}

	@Override
	public Id<RecipeSyncS2CPacket> getId() {
		return EmiNetwork.RECIPE_SYNC;
	}
}
