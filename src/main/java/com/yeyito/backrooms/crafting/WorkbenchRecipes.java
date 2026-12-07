package com.yeyito.backrooms.crafting;

import com.yeyito.backrooms.Backrooms;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;

/**
 * The workbench's recipe list (Crafting C1 v2). The client only learns recipes it has unlocked, but the workbench
 * search finds any crafting recipe, so the server sends every shaped/shapeless display on join and on reload.
 * Backrooms recipes are grouped by id: backrooms:level_N/... belong to Level N, the rest are General.
 */
public final class WorkbenchRecipes {
	public record Entry(Identifier id, RecipeDisplay display) {
		static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.composite(
				Identifier.STREAM_CODEC, Entry::id, RecipeDisplay.STREAM_CODEC, Entry::display, Entry::new);
	}

	public record Payload(List<Entry> recipes) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "workbench_recipes"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.composite(
				Entry.CODEC.apply(ByteBufCodecs.list()), Payload::recipes, Payload::new);

		@Override
		public Type<Payload> type() {
			return TYPE;
		}
	}

	private WorkbenchRecipes() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().registerLarge(Payload.TYPE, Payload.CODEC, 16 << 20);
		ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> send(player));
	}

	private static void send(ServerPlayer player) {
		if (!ServerPlayNetworking.canSend(player, Payload.TYPE)) return;
		List<Entry> out = new ArrayList<>();
		for (RecipeHolder<?> holder : player.level().getServer().getRecipeManager().getRecipes()) {
			if (holder.value().getType() != RecipeType.CRAFTING) continue;
			for (RecipeDisplay d : holder.value().display()) {
				if (d instanceof ShapedCraftingRecipeDisplay || d instanceof ShapelessCraftingRecipeDisplay) out.add(new Entry(holder.id().identifier(), d));
			}
		}
		ServerPlayNetworking.send(player, new Payload(out));
	}
}
