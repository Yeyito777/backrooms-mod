package com.yeyito.backrooms.player;

import com.mojang.serialization.Codec;
import com.yeyito.backrooms.Backrooms;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.yeyito.backrooms.item.BackroomsItems;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * One life's run through the levels (design/LOOP.md): the deepest level reached, and whether the player got out. Getting
 * out takes the Key to the Exit to a door: the screen goes bright ("You got out."), and going on from there wakes you
 * in the overworld, which is the outside.
 */
public final class Run {
	/** Deepest Backrooms level number reached; 0 at the start. */
	public static final AttachmentType<Integer> DEEPEST = AttachmentRegistry.create(id("deepest"), b -> b
			.initializer(() -> 0).persistent(Codec.INT).copyOnDeath().syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));
	/** 1 while the "You got out." screen is up (waiting to go outside), 2 once outside. */
	public static final AttachmentType<Integer> ESCAPED = AttachmentRegistry.create(id("escaped"), b -> b
			.initializer(() -> 0).persistent(Codec.INT).copyOnDeath().syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/** Server -> client: you got out; show the ending. */
	public record Escaped() implements CustomPacketPayload {
		public static final Type<Escaped> TYPE = new Type<>(id("escaped"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Escaped> CODEC = StreamCodec.unit(new Escaped());

		@Override
		public Type<Escaped> type() {
			return TYPE;
		}
	}

	/** Client -> server: the ending's "Go outside". */
	public record GoOutside() implements CustomPacketPayload {
		public static final Type<GoOutside> TYPE = new Type<>(id("go_outside"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GoOutside> CODEC = StreamCodec.unit(new GoOutside());

		@Override
		public Type<GoOutside> type() {
			return TYPE;
		}
	}

	/** People this close to the door when it opens get out with the one holding the key. */
	public static final double TOGETHER = 8;

	private Run() {}

	public static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Escaped.TYPE, Escaped.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GoOutside.TYPE, GoOutside.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(GoOutside.TYPE, (p, ctx) -> goOutside(ctx.player()));
		// The ending survives a trip to the title screen or a lost connection. Its menu and protection don't.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer p = handler.getPlayer();
			if (p.getAttachedOrElse(ESCAPED, 0) == 1) showEnding(p);
		});
		// The Key to the Exit opens the Exit from any door.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!player.getItemInHand(hand).is(BackroomsItems.EXIT_KEY) || player.isSpectator()) return InteractionResult.PASS;
			if (!(level.getBlockState(hit.getBlockPos()).getBlock() instanceof DoorBlock)) return InteractionResult.PASS;
			if (level instanceof ServerLevel server && player instanceof ServerPlayer sp && !escaped(sp)) escape(server, hit.getBlockPos());
			return InteractionResult.SUCCESS;
		});
	}

	public static int deepest(ServerPlayer p) {
		return p.getAttachedOrElse(DEEPEST, 0);
	}

	public static void reached(ServerPlayer p, int level) {
		if (level > deepest(p)) p.setAttached(DEEPEST, level);
	}

	public static boolean escaped(ServerPlayer p) {
		return p.getAttachedOrElse(ESCAPED, 0) > 0;
	}

	/** The Key to the Exit opened the door at {@code door}: everyone alive near it gets out. */
	public static void escape(ServerLevel level, BlockPos door) {
		level.playSound(null, door, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0f, 0.6f);
		List<ServerPlayer> out = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && !escaped(p)
				&& p.distanceToSqr(Vec3.atCenterOf(door)) <= TOGETHER * TOGETHER);
		for (ServerPlayer p : out) {
			p.setAttached(ESCAPED, 1);
			showEnding(p);
			RunLog.escaped(p);
		}
	}

	private static void showEnding(ServerPlayer p) {
		p.getAbilities().invulnerable = true;
		p.onUpdateAbilities();
		ServerPlayNetworking.send(p, new Escaped());
	}

	/** From the ending screen: wake up outside, in the overworld, on the surface near its middle. */
	public static void goOutside(ServerPlayer p) {
		if (p.getAttachedOrElse(ESCAPED, 0) != 1) return;
		ServerLevel overworld = p.level().getServer().overworld();
		int x = 0, z = 0;
		overworld.getChunk(x >> 4, z >> 4);
		int y = overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		p.setAttached(ESCAPED, 2);
		p.getAbilities().invulnerable = false;
		p.onUpdateAbilities();
		if (p.gameMode() == GameType.SPECTATOR) p.setGameMode(GameType.SURVIVAL);
		p.teleport(new TeleportTransition(overworld, new Vec3(x + 0.5, y, z + 0.5), Vec3.ZERO, p.getYRot(), 0, TeleportTransition.DO_NOTHING));
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, path);
	}
}
