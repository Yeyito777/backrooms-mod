package com.yeyito.backrooms.client.level;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The columns this client has seen, per world (singleplayer save or server address) and dimension, plus the recent
 * path walked. Four times a second it looks around the player at eye level: the open floor within a short walk (walls
 * stop it), the walls bounding it, and the walls straight down the corridors from where the player stands. A column is a wall
 * if something solid stands there at eye level, else floor. Kept in game dir backrooms/maps/, so it survives relogging.
 */
public final class ExploredMap {
	private static final Logger LOG = LoggerFactory.getLogger("backrooms/map");
	public static final byte UNKNOWN = 0, FLOOR = 1, WALL = 2;
	private static final int REGION = 64, SEE = 20, SCAN_TICKS = 5, SAVE_TICKS = 1200, TRAIL_MAX = 600, TRAIL_JUMP = 4;
	private static final int MAGIC = 0x42524D50, VERSION = 1;

	private static String worldKey;
	private static Identifier dim;
	private static final Map<Long, byte[]> regions = new HashMap<>();
	/** Trail points {x, z}; a point {Integer.MIN_VALUE, 0} breaks the line (teleports). */
	private static final ArrayDeque<int[]> trail = new ArrayDeque<>();
	private static int version, ticks;
	private static boolean dirty;
	private static int lastScanX = Integer.MIN_VALUE, lastScanZ, lastScanY;
	private static int lastScanTick = -1000;

	private ExploredMap() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(ExploredMap::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(ExploredMap::close));
	}

	/** Bumped whenever a column or the trail changes; the map view re-draws when it moves. */
	public static int version() {
		return version;
	}

	public static Identifier dimension() {
		return dim;
	}

	public static byte at(int x, int z) {
		byte[] r = regions.get(key(Math.floorDiv(x, REGION), Math.floorDiv(z, REGION)));
		return r == null ? UNKNOWN : r[Math.floorMod(z, REGION) * REGION + Math.floorMod(x, REGION)];
	}

	public static Iterable<int[]> trail() {
		return trail;
	}

	public static boolean isBreak(int[] p) {
		return p[0] == Integer.MIN_VALUE;
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		Player player = mc.player;
		if (level == null || player == null) return;
		ticks++;
		String w = worldKey(mc);
		Identifier d = level.dimension().identifier();
		if (!w.equals(worldKey) || !d.equals(dim)) {
			close();
			worldKey = w;
			dim = d;
			load();
		}
		BlockPos feet = player.blockPosition();
		walk(feet.getX(), feet.getZ());
		int eyeY = (int) Math.floor(player.getEyeY());
		boolean moved = feet.getX() != lastScanX || feet.getZ() != lastScanZ || eyeY != lastScanY;
		// Scan a few times a second while moving, and once a second standing still (doors open, walls get broken).
		if (ticks - lastScanTick >= (moved ? SCAN_TICKS : 20)) {
			lastScanTick = ticks;
			lastScanX = feet.getX();
			lastScanZ = feet.getZ();
			lastScanY = eyeY;
			scan(level, feet.getX(), eyeY, feet.getZ());
		}
		if (dirty && ticks % SAVE_TICKS == 0) save();
	}

	private static void walk(int x, int z) {
		int[] last = trail.peekLast();
		if (last != null && !isBreak(last)) {
			int dx = Math.abs(x - last[0]), dz = Math.abs(z - last[1]);
			if (dx == 0 && dz == 0) return;
			if (dx > TRAIL_JUMP || dz > TRAIL_JUMP) trail.addLast(new int[] {Integer.MIN_VALUE, 0});
		}
		trail.addLast(new int[] {x, z});
		while (trail.size() > TRAIL_MAX || (!trail.isEmpty() && isBreak(trail.peekFirst()))) trail.removeFirst();
		version++;
		dirty = true;
	}

	// ---------- looking around ----------

	private static final int N = SEE * 2 + 1, ROOM = 11, WALK = 16;
	private static final int[][] AROUND = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
	private static final int[] dist = new int[N * N], queue = new int[N * N];
	private static final byte[] solid = new byte[N * N]; // 0 open, 1 solid see-through, 2 solid opaque, 3 not loaded

	private static void scan(ClientLevel level, int px, int y, int pz) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dz = -SEE; dz <= SEE; dz++) {
			for (int dx = -SEE; dx <= SEE; dx++) {
				int x = px + dx, z = pz + dz, i = (dz + SEE) * N + dx + SEE;
				if (dx * dx + dz * dz > SEE * SEE) continue;
				if (!level.hasChunk(x >> 4, z >> 4)) {
					solid[i] = 3;
					continue;
				}
				BlockState s = level.getBlockState(pos.set(x, y, z));
				if (s.isAir()) solid[i] = 0;
				else if (s.getBlock() instanceof DoorBlock) solid[i] = s.getValue(DoorBlock.OPEN) ? (byte) 0 : 2;
				else if (s.getCollisionShape(level, pos).isEmpty()) solid[i] = s.canOcclude() ? (byte) 2 : 0;
				else solid[i] = s.canOcclude() ? (byte) 2 : 1;
			}
		}
		// The open floor reachable within a short walk (walls stop it, so it reveals the room you're in, not the next
		// one through the wall), the walls around that floor, and the walls straight down the four corridors from here.
		boolean changed = false;
		java.util.Arrays.fill(dist, -1);
		int head = 0, tail = 0;
		int c0 = SEE * N + SEE;
		dist[c0] = 0;
		queue[tail++] = c0;
		while (head < tail) {
			int i = queue[head++], dx = i % N - SEE, dz = i / N - SEE;
			changed |= set(px + dx, pz + dz, FLOOR);
			for (int[] d : AROUND) {
				int nx = dx + d[0], nz = dz + d[1];
				if (Math.abs(nx) > SEE || Math.abs(nz) > SEE) continue;
				int j = (nz + SEE) * N + nx + SEE;
				int s = solid[j];
				if (s == 1 || s == 2) changed |= set(px + nx, pz + nz, WALL);
				boolean step = d[0] == 0 || d[1] == 0;
				if (!step || s != 0 || dist[j] >= 0 || dist[i] >= WALK || nx * nx + nz * nz > ROOM * ROOM) continue;
				dist[j] = dist[i] + 1;
				queue[tail++] = j;
			}
		}
		for (int[] d : AROUND) {
			if (d[0] != 0 && d[1] != 0) continue;
			for (int k = 1; k <= SEE; k++) {
				int dx = d[0] * k, dz = d[1] * k, s = solid[(dz + SEE) * N + dx + SEE];
				if (s == 3) break;
				if (s != 0) {
					changed |= set(px + dx, pz + dz, WALL);
					break;
				}
				// the corridor's sides
				for (int side = -1; side <= 1; side += 2) {
					int sx = dx + d[1] * side, sz = dz + d[0] * side;
					int t = solid[(sz + SEE) * N + sx + SEE];
					if (t == 1 || t == 2) changed |= set(px + sx, pz + sz, WALL);
				}
			}
		}
		if (changed) {
			version++;
			dirty = true;
		}
	}

	private static boolean set(int x, int z, byte v) {
		byte[] r = regions.computeIfAbsent(key(Math.floorDiv(x, REGION), Math.floorDiv(z, REGION)), k -> new byte[REGION * REGION]);
		int i = Math.floorMod(z, REGION) * REGION + Math.floorMod(x, REGION);
		if (r[i] == v) return false;
		r[i] = v;
		return true;
	}

	private static long key(int rx, int rz) {
		return (long) rx << 32 | (rz & 0xFFFFFFFFL);
	}

	// ---------- where it lives ----------

	private static Object keyOf;
	private static String keyCache;

	/** This world's key: the singleplayer save folder or the server address, file-name safe. */
	public static String worldKey(Minecraft mc) {
		Object owner = mc.getSingleplayerServer() != null ? mc.getSingleplayerServer() : mc.getCurrentServer();
		if (owner == keyOf && keyCache != null) return keyCache;
		keyOf = owner;
		if (mc.getSingleplayerServer() != null) {
			Path root = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
			keyCache = "sp-" + clean(String.valueOf(root.getFileName()));
		} else if (mc.getCurrentServer() != null) keyCache = "mp-" + clean(mc.getCurrentServer().ip);
		else keyCache = "other";
		return keyCache;
	}

	private static String clean(String s) {
		return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
	}

	private static Path file() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("backrooms").resolve("maps").resolve(worldKey)
				.resolve(clean(dim.getNamespace() + "_" + dim.getPath()) + ".dat");
	}

	private static void close() {
		if (worldKey != null && dirty) save();
		worldKey = null;
		dim = null;
		regions.clear();
		trail.clear();
		dirty = false;
		lastScanX = Integer.MIN_VALUE;
		version++;
	}

	private static void load() {
		Path f = file();
		if (!Files.exists(f)) return;
		try (InputStream raw = Files.newInputStream(f); DataInputStream in = new DataInputStream(new GZIPInputStream(raw))) {
			if (in.readInt() != MAGIC || in.readInt() != VERSION) return;
			int n = in.readInt();
			for (int k = 0; k < n; k++) {
				long key = in.readLong();
				byte[] r = new byte[REGION * REGION];
				in.readFully(r);
				regions.put(key, r);
			}
			int t = in.readInt();
			for (int k = 0; k < t; k++) trail.addLast(new int[] {in.readInt(), in.readInt()});
			version++;
		} catch (IOException e) {
			LOG.warn("Couldn't read explored map {}", f, e);
		}
	}

	private static void save() {
		Path f = file();
		try {
			Files.createDirectories(f.getParent());
			Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
			try (OutputStream raw = Files.newOutputStream(tmp); DataOutputStream out = new DataOutputStream(new GZIPOutputStream(raw))) {
				out.writeInt(MAGIC);
				out.writeInt(VERSION);
				out.writeInt(regions.size());
				for (Map.Entry<Long, byte[]> e : regions.entrySet()) {
					out.writeLong(e.getKey());
					out.write(e.getValue());
				}
				out.writeInt(trail.size());
				for (int[] p : trail) {
					out.writeInt(p[0]);
					out.writeInt(p[1]);
				}
			}
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			dirty = false;
		} catch (IOException e) {
			LOG.warn("Couldn't save explored map {}", f, e);
		}
	}

	/** Tests: write the map to disk now and forget it, as leaving the world does. */
	public static void flushForTests() {
		close();
	}

	/** Tests: where the current map is kept. */
	public static Path fileForTests() {
		return worldKey == null ? null : file();
	}
}
