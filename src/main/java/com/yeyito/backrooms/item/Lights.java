package com.yeyito.backrooms.item;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.block.CarriedLightBlock;
import com.yeyito.backrooms.inventory.Gear;
import com.yeyito.backrooms.inventory.PlayerStorage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Carried light: the flashlight's beam, glowsticks, the lighter's flame, and torches or lanterns worn in the doll's
 * Light slot. All of it is real block light on the server: an invisible {@link CarriedLightBlock} is set in an air
 * cell (the beam where the look ray lands, a glow at the holder's head, at a lit glowstick lying on the floor) and
 * moved only when that cell changes, so creatures, sanity and sleep see the same light the players do.
 *
 * <p>Each source claims its cells; a cell shows the brightest claim on it and goes back to air when the last claim
 * is released (moved, switched off, dropped, logged out, died, changed dimension, chunk unloaded, server stopping).
 * Only air is ever replaced. The block itself clears away once nothing claims it, so nothing is left behind.
 */
public final class Lights {
	/** On: a flashlight switched on, a cracked glowstick, a lighter with its flame up. */
	public static final DataComponentType<Unit> LIT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "lit"),
			DataComponentType.<Unit>builder().persistent(Unit.CODEC).networkSynchronized(Unit.STREAM_CODEC).build());

	public static final Block CARRIED_LIGHT = block();

	public static final SoundEvent FLASHLIGHT_ON = sound("item.flashlight.on");
	public static final SoundEvent FLASHLIGHT_OFF = sound("item.flashlight.off");
	public static final SoundEvent FLASHLIGHT_DIE = sound("item.flashlight.die");
	public static final SoundEvent BATTERY_IN = sound("item.battery.insert");
	public static final SoundEvent GLOWSTICK_CRACK = sound("item.glowstick.crack");
	public static final SoundEvent LIGHTER_OPEN = sound("item.lighter.open");
	public static final SoundEvent LIGHTER_CLOSE = sound("item.lighter.close");
	public static final SoundEvent LIGHTER_SPARK = sound("item.lighter.spark");
	public static final SoundEvent TUBE_FIT = sound("item.fluorescent_tube.fit");
	public static final SoundEvent SHUTTER_OPEN = sound("item.watchmans_lantern.open");
	public static final SoundEvent SHUTTER_CLOSE = sound("item.watchmans_lantern.close");

	/** Block light where the beam lands, and the dim spill around whoever holds it. */
	public static final int BEAM_LEVEL = 14, SPILL_LEVEL = 6;
	public static final int GLOW_LEVEL = 10, LIGHTER_LEVEL = 8;
	/** A struck road flare: as bright as light gets (Level1Items). */
	public static final int FLARE_LEVEL = 15;
	/** Brightest a worn or held torch or lantern gets (a lantern; a torch is one less, soul ones dimmer). */
	public static final int LANTERN_LEVEL = 13;
	/** The Watchman's Lantern, open: brighter than any lantern, and it never runs out. */
	public static final int WATCHMANS_LEVEL = 14;
	public static final double BEAM_RANGE = 18;
	/** Seconds of on-time in a full flashlight (12 min), a lighter's fuel (5 min), a glowstick's glow (9 min). */
	public static final int FLASHLIGHT_CHARGE = 720, LIGHTER_FUEL = 300, GLOW_SECONDS = 540;
	/** Under this much charge left (s) the beam starts to flicker. */
	public static final int LOW_CHARGE = 40;

	private static final int BEAM = 0, GLOW = 1;

	/** One source of light and the cells it holds: a player (beam + glow) or a glowstick lying on the floor. */
	private static final class Carrier {
		@Nullable ServerLevel level;
		final BlockPos[] pos = new BlockPos[2];
		final int[] lvl = new int[2];
		final Object[] key = {new Object(), new Object()};
		boolean shining;
		int flicker;
		int beamWait;
	}

	private static final Map<UUID, Carrier> PLAYERS = new HashMap<>();
	private static final Map<ItemEntity, Carrier> DROPS = new HashMap<>();
	/** Light something other than a player carries (a creature's lantern), by owner. */
	private static final Map<Object, Carrier> OTHERS = new HashMap<>();
	/** Per level: cell -> (claim key -> light level). */
	private static final Map<ServerLevel, Map<BlockPos, Map<Object, Integer>>> CLAIMS = new HashMap<>();

	private Lights() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Lights::tick);
		// DISCONNECT fires on the network thread: hand the block changes to the server thread. Doing them here made the
		// network thread wait on a chunk the stopping server never delivered, which hung the next world opened.
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			java.util.UUID id = handler.getPlayer().getUUID();
			server.execute(() -> {
				Carrier c = PLAYERS.remove(id);
				if (c != null) releaseAll(c);
			});
		});
		ServerEntityEvents.ENTITY_LOAD.register(Lights::entityLoaded);
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (entity instanceof ItemEntity item) {
				Carrier c = DROPS.remove(item);
				if (c != null) releaseAll(c);
			}
		});
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> dropClaimsIn(level, chunk.getPos()));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			PLAYERS.values().forEach(Lights::releaseAll);
			DROPS.values().forEach(Lights::releaseAll);
			OTHERS.values().forEach(Lights::releaseAll);
			PLAYERS.clear();
			DROPS.clear();
			OTHERS.clear();
			CLAIMS.clear();
		});
	}

	// ------------------------------------------------------------------ queries

	/** Whether this player's flashlight beam is on right now (held or worn, charged, not mid-flicker). */
	public static boolean isShining(ServerPlayer player) {
		Carrier c = PLAYERS.get(player.getUUID());
		return c != null && c.shining;
	}

	/** Whether any carried source claims this cell (CarriedLightBlock asks before it clears itself). */
	public static boolean claimed(ServerLevel level, BlockPos pos) {
		Map<BlockPos, Map<Object, Integer>> m = CLAIMS.get(level);
		return m != null && m.containsKey(pos);
	}

	/** Cells currently lit by carried sources in a level (QA). */
	public static List<BlockPos> cells(ServerLevel level) {
		Map<BlockPos, Map<Object, Integer>> m = CLAIMS.get(level);
		return m == null ? List.of() : List.copyOf(m.keySet());
	}

	/** The beam's cell for this player, or null when it isn't shining (QA). */
	public static @Nullable BlockPos beamCell(ServerPlayer player) {
		Carrier c = PLAYERS.get(player.getUUID());
		return c == null ? null : c.pos[BEAM];
	}

	public static boolean lit(ItemStack stack) {
		return stack.has(LIT);
	}

	/** Seconds left on a flashlight's charge, a lighter's fuel, a cracked glowstick's glow. */
	public static int left(ItemStack stack) {
		return stack.getMaxDamage() - stack.getDamageValue();
	}

	/** Spends {@code seconds}; returns false once nothing is left. */
	static boolean spend(ItemStack stack, int seconds) {
		stack.setDamageValue(Math.min(stack.getMaxDamage(), stack.getDamageValue() + seconds));
		return left(stack) > 0;
	}

	/** Light a held or worn torch or lantern gives: its block's own light, a little less, at most a lantern's. */
	public static int blockLight(ItemStack stack) {
		if (!(stack.getItem() instanceof BlockItem bi) || !stack.is(Gear.LIGHT)) return 0;
		int e = bi.getBlock().defaultBlockState().getLightEmission();
		return e <= 0 ? 0 : Math.max(1, Math.min(LANTERN_LEVEL, e - 2));
	}

	/** The glow a held or worn item gives around its holder (not counting a flashlight's beam). */
	public static int glow(ItemStack stack) {
		if (stack.isEmpty()) return 0;
		if (stack.is(BackroomsItems.GLOWSTICK)) return lit(stack) ? GLOW_LEVEL : 0;
		if (stack.is(BackroomsItems.LIGHTER)) return lit(stack) ? LIGHTER_LEVEL : 0;
		if (stack.is(Level1Items.ROAD_FLARE)) return lit(stack) ? FLARE_LEVEL : 0;
		if (stack.is(BackroomsItems.FLASHLIGHT)) return 0;
		if (stack.is(BackroomsItems.WATCHMANS_LANTERN)) return lit(stack) ? WATCHMANS_LEVEL : 0;
		return blockLight(stack);
	}

	/** A lit lighter in either hand (sleep/Warmth adds a little warmth). */
	public static boolean warmHands(Player p) {
		for (InteractionHand h : InteractionHand.values()) {
			ItemStack s = p.getItemInHand(h);
			if (s.is(BackroomsItems.LIGHTER) && lit(s)) return true;
		}
		return false;
	}

	public static void play(Entity at, SoundEvent sound, float volume, float pitch) {
		at.level().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	// ------------------------------------------------------------------ the tick

	private static void tick(MinecraftServer server) {
		boolean second = server.getTickCount() % 20 == 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Carrier c = PLAYERS.computeIfAbsent(p.getUUID(), u -> new Carrier());
			if (second) burn(p);
			update(p, c);
		}
		PLAYERS.entrySet().removeIf(e -> {
			if (server.getPlayerList().getPlayer(e.getKey()) != null) return false;
			releaseAll(e.getValue());
			return true;
		});
		// a copy: discarding a burnt-out drop unloads it, and the unload handler takes it out of DROPS
		for (Map.Entry<ItemEntity, Carrier> e : new java.util.ArrayList<>(DROPS.entrySet())) {
			ItemEntity item = e.getKey();
			ItemStack stack = item.getItem();
			if (second && item.isAlive() && lit(stack) && !spend(stack, 1)) {
				item.discard();
			}
			if (!item.isAlive() || !lights(stack)) {
				releaseAll(e.getValue());
				DROPS.remove(item);
				continue;
			}
			ServerLevel level = (ServerLevel) item.level();
			BlockPos at = item.blockPosition();
			if (!free(level, at)) at = at.above();
			set(e.getValue(), level, GLOW, free(level, at) ? at : null, glow(stack));
			if (stack.is(Level1Items.ROAD_FLARE)) flareSmoke(level, item.position(), server.getTickCount());
		}
		if (server.getTickCount() % 3 == 0) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				for (InteractionHand h : InteractionHand.values()) {
					if (p.getItemInHand(h).is(Level1Items.ROAD_FLARE) && lit(p.getItemInHand(h))) {
						Vec3 side = p.getViewVector(1.0F).yRot(h == InteractionHand.MAIN_HAND ? -0.6F : 0.6F).scale(0.5);
						flareSmoke(p.level(), p.position().add(side.x, 1.0, side.z), server.getTickCount());
					}
				}
			}
		}
	}

	/** Lying on the floor, a lit glowstick or flare keeps its light (and a flare its glow cell's level). */
	private static boolean lights(ItemStack stack) {
		return lit(stack) && (stack.is(BackroomsItems.GLOWSTICK) || stack.is(Level1Items.ROAD_FLARE));
	}

	/** A burning flare's sparks and red smoke, and its hiss now and then. */
	private static void flareSmoke(ServerLevel level, Vec3 at, int tick) {
		level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0xFF3020, 1.2F), at.x, at.y + 0.15, at.z, 2, 0.05, 0.05, 0.05, 0.0);
		if (tick % 6 == 0) level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME, at.x, at.y + 0.1, at.z, 1, 0.03, 0.02, 0.03, 0.01);
		if (tick % 9 == 0) level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, at.x, at.y + 0.3, at.z, 1, 0.05, 0.05, 0.05, 0.01);
		if (tick % 40 == 0) level.playSound(null, at.x, at.y, at.z, Level1Items.FLARE_HISS, SoundSource.PLAYERS, 0.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
	}

	/** Once a second: lit glowsticks anywhere in the inventory burn down, flashlights in use drain, lighters burn fuel. */
	private static void burn(ServerPlayer p) {
		Inventory inv = p.getInventory();
		ItemStack main = p.getMainHandItem(), off = p.getOffhandItem();
		boolean creative = p.hasInfiniteMaterials();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty() || !lit(s)) continue;
			if (s.is(BackroomsItems.GLOWSTICK) || s.is(Level1Items.ROAD_FLARE)) {
				if (!spend(s, 1)) inv.setItem(i, ItemStack.EMPTY);
			} else if (s.is(BackroomsItems.LIGHTER)) {
				if (s != main && s != off) {
					s.remove(LIT);   // put away: the lid snaps shut
				} else if (!creative && !spend(s, 1)) {
					s.remove(LIT);
					play(p, LIGHTER_CLOSE, 0.6F, 0.8F);
				}
			}
		}
		ItemStack torch = flashlight(p);   // on, in hand or worn: drains, flickering or not
		if (torch != null && !creative && !spend(torch, 1)) {
			torch.remove(LIT);
			play(p, FLASHLIGHT_DIE, 0.8F, 1.0F);
		}
	}

	/** The flashlight this player is using: held (main hand first) or worn, switched on and charged; else null. */
	private static @Nullable ItemStack flashlight(ServerPlayer p) {
		for (InteractionHand h : InteractionHand.values()) {
			ItemStack s = p.getItemInHand(h);
			if (s.is(BackroomsItems.FLASHLIGHT) && lit(s) && left(s) > 0) return s;
		}
		ItemStack worn = worn(p);
		if (worn.is(BackroomsItems.FLASHLIGHT) && lit(worn) && left(worn) > 0) return worn;
		return null;
	}

	public static ItemStack worn(Player p) {
		return p.getInventory().getItem(PlayerStorage.LIGHT);
	}

	private static void update(ServerPlayer p, Carrier c) {
		ServerLevel level = p.level();
		if (!p.isAlive() || p.isSpectator()) {
			releaseAll(c);
			c.shining = false;
			return;
		}
		if (c.level != null && c.level != level) releaseAll(c);
		// worn, a flashlight is simply on (it's your light) while it has charge
		ItemStack worn = worn(p);
		if (worn.is(BackroomsItems.FLASHLIGHT) && !lit(worn) && left(worn) > 0) {
			worn.set(LIT, Unit.INSTANCE);
			play(p, FLASHLIGHT_ON, 0.5F, 1.0F);
		}
		int glow = Math.max(glow(p.getMainHandItem()), Math.max(glow(p.getOffhandItem()), glow(worn)));
		ItemStack torch = flashlight(p);
		boolean beam = torch != null;
		if (beam && left(torch) <= LOW_CHARGE) {
			// a dying battery: the beam drops out now and then, more often the lower it gets
			if (c.flicker > 0) c.flicker--;
			else if (p.getRandom().nextInt(10 + 2 * left(torch)) == 0) c.flicker = 2 + p.getRandom().nextInt(left(torch) < 10 ? 10 : 4);
			if (c.flicker > 0) beam = false;
		} else {
			c.flicker = 0;
		}
		if (beam) glow = Math.max(glow, SPILL_LEVEL);
		c.shining = beam;

		BlockPos head = BlockPos.containing(p.getEyePosition());
		BlockPos glowAt = glow <= 0 ? null : free(level, head) ? head : free(level, p.blockPosition()) ? p.blockPosition() : null;
		set(c, level, GLOW, near(c, GLOW, level, glowAt, 1), glow);

		if (!beam) {
			set(c, level, BEAM, null, 0);
			c.beamWait = 0;
		} else if (c.beamWait > 0) {
			c.beamWait--;
		} else {
			BlockPos at = aim(level, p);
			if (at != null && at.equals(c.pos[GLOW])) at = null;   // pressed to a wall: the spill already lights it
			BlockPos before = c.pos[BEAM];
			set(c, level, BEAM, near(c, BEAM, level, at, 3), BEAM_LEVEL);
			if (before != null && !before.equals(c.pos[BEAM])) c.beamWait = 2;   // re-light at most every third tick
		}
	}

	/**
	 * Where a cell should go: {@code want}, unless the cell it already holds is within {@code distSqr} of it (a small
	 * step or a twitch of the aim isn't worth relighting for: every move recomputes light and re-meshes nearby).
	 */
	private static @Nullable BlockPos near(Carrier c, int slot, ServerLevel level, @Nullable BlockPos want, int distSqr) {
		BlockPos have = c.pos[slot];
		// A door, web or other block can replace the old light. Don't stick to an obstructed cell.
		if (want == null || have == null || c.level != level || have.equals(want)) return want;
		return have.distSqr(want) <= distSqr && free(level, have) ? have : want;
	}

	/** The air cell where the look ray lands (just in front of what it hits), within {@link #BEAM_RANGE}. */
	private static @Nullable BlockPos aim(ServerLevel level, ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 dir = p.getViewVector(1.0F);
		Vec3 end = eye.add(dir.scale(BEAM_RANGE));
		BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 at = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation().subtract(dir.scale(0.3));
		for (int i = 0; i < 6; i++) {
			BlockPos cell = BlockPos.containing(at);
			if (free(level, cell)) return cell;
			at = at.subtract(dir.scale(0.5));
			if (at.distanceToSqr(eye) < 1) break;
		}
		return null;
	}

	private static void entityLoaded(Entity entity, ServerLevel level) {
		if (!(entity instanceof ItemEntity item)) return;
		ItemStack s = item.getItem();
		if (s.is(BackroomsItems.LIGHTER) && lit(s)) s.remove(LIT);   // let go of, it shuts
		if (lights(s)) DROPS.computeIfAbsent(item, i -> new Carrier());
	}

	// ------------------------------------------------------------------ other carriers

	/**
	 * Light carried by something that isn't a player (the Night Watchman's lantern): a glow cell around it and a beam
	 * cell where it points (null or level 0: none). Like a player's, a cell moves only when it changes by more than a
	 * step; only air takes the light. {@link #putOut} lets it go.
	 */
	public static void carry(Object owner, ServerLevel level, @Nullable BlockPos glow, int glowLevel, @Nullable BlockPos beam, int beamLevel) {
		Carrier c = OTHERS.computeIfAbsent(owner, o -> new Carrier());
		if (c.level != null && c.level != level) releaseAll(c);
		set(c, level, GLOW, near(c, GLOW, level, glow, 1), glowLevel);
		set(c, level, BEAM, near(c, BEAM, level, beam, 2), beamLevel);
		c.shining = c.pos[BEAM] != null;
	}

	public static void putOut(Object owner) {
		Carrier c = OTHERS.remove(owner);
		if (c != null) releaseAll(c);
	}

	/** Whether a cell can take carried light (air, or carried light already). */
	public static boolean canLight(ServerLevel level, BlockPos pos) {
		return free(level, pos);
	}

	// ------------------------------------------------------------------ cells

	/** A cell light may go in: air, or one of ours. */
	private static boolean free(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) return false;
		BlockState s = level.getBlockState(pos);
		return s.isAir() || s.is(CARRIED_LIGHT);
	}

	/** Moves one of a carrier's cells to {@code pos} at {@code lvl} (null or 0: none). */
	private static void set(Carrier c, ServerLevel level, int slot, @Nullable BlockPos pos, int lvl) {
		if (pos == null || lvl <= 0) {
			pos = null;
			lvl = 0;
		}
		if (c.level == level && java.util.Objects.equals(c.pos[slot], pos) && c.lvl[slot] == lvl) {
			// The holder may be stationary even though the replaceable block was cleared.
			if (pos != null && level.isLoaded(pos) && level.getBlockState(pos).isAir()) refresh(level, pos);
			return;
		}
		if (c.pos[slot] != null && c.level != null) release(c.level, c.pos[slot], c.key[slot]);
		c.pos[slot] = null;
		c.lvl[slot] = 0;
		c.level = level;
		if (pos != null && claim(level, pos.immutable(), c.key[slot], lvl)) {
			c.pos[slot] = pos.immutable();
			c.lvl[slot] = lvl;
		}
	}

	private static void releaseAll(Carrier c) {
		if (c.level != null) {
			for (int i = 0; i < 2; i++) if (c.pos[i] != null) release(c.level, c.pos[i], c.key[i]);
		}
		c.pos[BEAM] = c.pos[GLOW] = null;
		c.lvl[BEAM] = c.lvl[GLOW] = 0;
		c.shining = false;
	}

	private static boolean claim(ServerLevel level, BlockPos pos, Object key, int lvl) {
		if (!free(level, pos)) return false;
		CLAIMS.computeIfAbsent(level, l -> new HashMap<>()).computeIfAbsent(pos, q -> new HashMap<>(2)).put(key, lvl);
		refresh(level, pos);
		return true;
	}

	private static void release(ServerLevel level, BlockPos pos, Object key) {
		Map<BlockPos, Map<Object, Integer>> m = CLAIMS.get(level);
		if (m == null) return;
		Map<Object, Integer> here = m.get(pos);
		if (here == null) return;
		here.remove(key);
		if (here.isEmpty()) m.remove(pos);
		refresh(level, pos);
	}

	/** Sets the cell to the brightest claim on it, or back to air; never touches anything but air and our light. */
	private static void refresh(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) return;
		BlockState now = level.getBlockState(pos);
		if (!now.isAir() && !now.is(CARRIED_LIGHT)) return;
		Map<BlockPos, Map<Object, Integer>> m = CLAIMS.get(level);
		Map<Object, Integer> here = m == null ? null : m.get(pos);
		int max = 0;
		if (here != null) for (int v : here.values()) max = Math.max(max, v);
		BlockState want = max > 0 ? CARRIED_LIGHT.defaultBlockState().setValue(CarriedLightBlock.LEVEL, max) : Blocks.AIR.defaultBlockState();
		if (now != want) level.setBlock(pos, want, Block.UPDATE_ALL);
	}

	/** A chunk going away: forget claims in it (the light block clears itself if it was saved with the chunk). */
	private static void dropClaimsIn(ServerLevel level, ChunkPos chunk) {
		Map<BlockPos, Map<Object, Integer>> m = CLAIMS.get(level);
		if (m == null) return;
		List<BlockPos> gone = new ArrayList<>();
		for (BlockPos p : m.keySet()) if (ChunkPos.containing(p).equals(chunk)) gone.add(p);
		if (gone.isEmpty()) return;
		for (BlockPos p : gone) m.remove(p);
		for (Carrier c : PLAYERS.values()) forget(c, level, gone);
		for (Carrier c : DROPS.values()) forget(c, level, gone);
		for (Carrier c : OTHERS.values()) forget(c, level, gone);
	}

	private static void forget(Carrier c, ServerLevel level, List<BlockPos> gone) {
		if (c.level != level) return;
		for (int i = 0; i < 2; i++) if (c.pos[i] != null && gone.contains(c.pos[i])) { c.pos[i] = null; c.lvl[i] = 0; }
	}

	// ------------------------------------------------------------------ registration

	private static Block block() {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "carried_light");
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
		return Registry.register(BuiltInRegistries.BLOCK, key, new CarriedLightBlock(BlockBehaviour.Properties.of().setId(key)
				.mapColor(MapColor.NONE).sound(SoundType.EMPTY).replaceable().noCollision().noLootTable().instabreak()
				.pushReaction(PushReaction.POPPED).lightLevel(s -> s.getValue(CarriedLightBlock.LEVEL))));
	}

	private static SoundEvent sound(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
