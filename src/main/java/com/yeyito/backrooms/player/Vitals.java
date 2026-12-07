package com.yeyito.backrooms.player;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * The player's Backrooms stats beyond vanilla's, saved with the player and synced to them. Nothing drains them yet;
 * the HUD and the Health tab read them.
 */
public final class Vitals {
	/** Sanity, 0-1. */
	public static final AttachmentType<Float> SANITY = AttachmentRegistry.create(id("sanity"), b -> b
			.initializer(() -> 1.0f).persistent(Codec.floatRange(0, 1)).syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));
	/** Thirst in half drops, 0-20, like food. */
	public static final AttachmentType<Integer> THIRST = AttachmentRegistry.create(id("thirst"), b -> b
			.initializer(() -> 20).persistent(Codec.intRange(0, 20)).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	private Vitals() {}

	public static void init() {}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("backrooms", path);
	}

	public static float sanity(Player p) {
		return p.getAttachedOrCreate(SANITY);
	}

	public static int thirst(Player p) {
		return p.getAttachedOrCreate(THIRST);
	}

	public static void setSanity(Player p, float v) {
		p.setAttached(SANITY, Math.max(0, Math.min(1, v)));
	}

	public static void setThirst(Player p, int v) {
		p.setAttached(THIRST, Math.max(0, Math.min(20, v)));
	}
}
