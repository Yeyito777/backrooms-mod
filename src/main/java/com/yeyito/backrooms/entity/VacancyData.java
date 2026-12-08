package com.yeyito.backrooms.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.world.Level0;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;

/**
 * What the Vacancy leaves in Level 0's save: who has met it (it comes for each player once per world), and blocks
 * waiting to be put back (a dead or fed Vacancy's room relaxing ring by ring, and doorways its heart opened through
 * a wall). Restores run whenever their chunk is loaded, so a room or a doorway is never left half-changed by a
 * restart.
 */
public final class VacancyData extends SavedData {
	/** A block to put back at game time {@code due}; {@code clear}: wait until nothing stands in it (doorways). */
	public record Pending(BlockPos pos, BlockState state, long due, boolean clear) {
		static final Codec<Pending> CODEC = RecordCodecBuilder.create(i -> i.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(Pending::pos),
				BlockState.CODEC.fieldOf("state").forGetter(Pending::state),
				Codec.LONG.fieldOf("due").forGetter(Pending::due),
				Codec.BOOL.fieldOf("clear").forGetter(Pending::clear)).apply(i, Pending::new));
	}

	private static final Codec<VacancyData> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.listOf().fieldOf("met").forGetter(d -> new ArrayList<>(d.met)),
			Pending.CODEC.listOf().fieldOf("pending").forGetter(d -> d.pending)).apply(i, VacancyData::new));
	public static final SavedDataType<VacancyData> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "vacancy"), VacancyData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Set<UUID> met = new HashSet<>();
	private final List<Pending> pending = new ArrayList<>();

	private VacancyData() {}

	private VacancyData(List<UUID> met, List<Pending> pending) {
		this.met.addAll(met);
		this.pending.addAll(pending);
	}

	public static VacancyData get(ServerLevel level) {
		return level.getServer().getLevel(Level0.LEVEL) instanceof ServerLevel l0 ? l0.getDataStorage().computeIfAbsent(TYPE)
				: level.getDataStorage().computeIfAbsent(TYPE);
	}

	public boolean met(UUID player) {
		return met.contains(player);
	}

	public void meet(UUID player) {
		if (met.add(player)) setDirty();
	}

	/** Forgets a player (QA). */
	public void forget(UUID player) {
		if (met.remove(player)) setDirty();
	}

	public void schedule(BlockPos pos, BlockState state, long due, boolean clear) {
		pending.add(new Pending(pos.immutable(), state, due, clear));
		setDirty();
	}

	public int pendingCount() {
		return pending.size();
	}

	static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (!level.dimension().equals(Level0.LEVEL)) return;
			VacancyData d = level.getDataStorage().get(TYPE);
			if (d != null && !d.pending.isEmpty()) d.tick(level);
		});
	}

	private void tick(ServerLevel level) {
		long now = level.getGameTime();
		boolean changed = false;
		for (int i = 0; i < pending.size(); i++) {
			Pending p = pending.get(i);
			if (p.due > now || !level.isLoaded(p.pos)) continue;
			if (p.clear && !level.getEntitiesOfClass(Entity.class, new AABB(p.pos), e -> !e.isSpectator() && e.isAlive() && !(e instanceof Vacancy)).isEmpty()) {
				pending.set(i, new Pending(p.pos, p.state, now + 10, true));
				changed = true;
				continue;
			}
			level.setBlock(p.pos, p.state, Block.UPDATE_ALL);
			pending.remove(i--);
			changed = true;
		}
		if (changed) setDirty();
	}
}
