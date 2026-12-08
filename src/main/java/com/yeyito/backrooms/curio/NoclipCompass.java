package com.yeyito.backrooms.curio;

import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0ExitFinder;
import com.yeyito.backrooms.world.LevelExits;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * The Noclip Compass: its needle points at the nearest way out of the level you're in (LevelExits), through walls.
 * The server keeps the target on the stack as an untracked lodestone target, so vanilla's compass needle does the
 * pointing (items/noclip_compass.json); with no known exit on the level it has no target and the needle spins.
 * Searches run in the background, again once the holder has moved {@link #MOVE} blocks.
 */
public final class NoclipCompass {
	/** How far the needle can feel a way out, in blocks. */
	public static final int RADIUS = 320;
	private static final int MOVE = 6;

	private static final class Search {
		@Nullable ResourceKey<Level> dim;
		@Nullable BlockPos from, found;
		@Nullable CompletableFuture<BlockPos> pending;
	}

	private static final Map<UUID, Search> SEARCHES = new ConcurrentHashMap<>();

	private NoclipCompass() {}

	public static void init() {
		LevelExits.register(Level0.LEVEL, new Level0ExitFinder());
		LevelExits.register(com.yeyito.backrooms.world.Level1.LEVEL, com.yeyito.backrooms.world.GridExitFinder.level1());
		LevelExits.register(com.yeyito.backrooms.world.Level2.LEVEL, com.yeyito.backrooms.world.GridExitFinder.level2());
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SEARCHES.remove(handler.player.getUUID()));
	}

	/** Where this player's compass points now (null: no known exit here, or still searching). */
	public static @Nullable GlobalPos target(ServerPlayer p) {
		ServerLevel level = p.level();
		LevelExits.Finder finder = LevelExits.get(level.dimension());
		Search s = SEARCHES.computeIfAbsent(p.getUUID(), u -> new Search());
		if (s.dim != level.dimension()) {
			s.dim = level.dimension();
			s.from = s.found = null;
			s.pending = null;
		}
		if (finder == null) return null;
		if (s.pending != null && s.pending.isDone()) {
			s.found = s.pending.isCompletedExceptionally() ? null : s.pending.getNow(null);
			s.pending = null;
		}
		BlockPos pos = p.blockPosition();
		if (s.pending == null && (s.from == null || s.from.distSqr(pos) > MOVE * MOVE)) {
			long seed = level.getSeed();
			s.from = pos;
			s.pending = CompletableFuture.supplyAsync(() -> finder.nearest(seed, pos, RADIUS), Util.backgroundExecutor().forName("noclip_compass"));
		}
		return s.found == null ? null : GlobalPos.of(level.dimension(), s.found);
	}

	/** The compass item: keeps its lodestone target on the nearest exit. */
	public static class CompassItem extends Item {
		public CompassItem(Properties props) {
			super(props);
		}

		@Override
		public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
			if (!(owner instanceof ServerPlayer p) || (level.getGameTime() + p.getId()) % 5 != 0) return;
			GlobalPos t = target(p);
			LodestoneTracker want = t == null ? null : new LodestoneTracker(Optional.of(t), false);
			if (Objects.equals(stack.get(DataComponents.LODESTONE_TRACKER), want)) return;
			if (want == null) stack.remove(DataComponents.LODESTONE_TRACKER);
			else stack.set(DataComponents.LODESTONE_TRACKER, want);
		}
	}
}
