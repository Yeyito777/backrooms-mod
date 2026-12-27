package com.yeyito.backrooms.gametest.server;

import com.mojang.authlib.GameProfile;
import com.yeyito.backrooms.world.Level0;
import com.yeyito.backrooms.world.Level0Layout;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;

/** Helpers for the headless tests: the server, Level 0, a stand-in player, commands. */
public final class Headless {
	/** The stand-in players: their connection isn't on the server's list, so the server wouldn't tick them by itself. */
	// Respawning replaces the player but keeps its connection.
	private static final Map<ServerGamePacketListenerImpl, EmbeddedChannel> PLAYERS = new LinkedHashMap<>();

	static {
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			// The test server runs ticks back to back and only runs the levels' queued chunk tasks when a tick leaves
			// time over, which it never does: chunks would load but never finish becoming entity-ticking (their
			// entities frozen, or never seen). A real server runs them between ticks; so does this.
			for (ServerLevel level : s.getAllLevels()) settle(level);
			for (var listener : List.copyOf(PLAYERS.keySet())) {
				ServerPlayer p = listener.getPlayer();
				if (p.isRemoved() && !s.getPlayerList().getPlayers().contains(p)) leave(p);
				else {
					// a client's first movement packet in a new dimension ends the change (until then the player is
					// invulnerable and its portal cooldown never runs down, so it could never take another exit)
					if (p.isChangingDimension()) p.hasChangedDimension();
					p.doTick();
					// a client's movement packets move its chunk tickets along with it; a stand-in sends none
					if (!p.isRemoved()) p.level().getChunkSource().move(p);
				}
			}
		});
	}

	private Headless() {}

	public static MinecraftServer server(GameTestHelper helper) {
		return helper.getLevel().getServer();
	}

	public static ServerLevel level0(GameTestHelper helper) {
		return server(helper).getLevel(Level0.LEVEL);
	}

	public static long seed(GameTestHelper helper) {
		return server(helper).overworld().getSeed();
	}

	public static void command(GameTestHelper helper, String command) {
		MinecraftServer s = server(helper);
		s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), command);
	}

	/**
	 * A survival player joined over an in-memory connection and standing at (x, y, z) in the given level: it counts
	 * as a player everywhere on the server (player list, kills, spawn rules) and ticks every game tick like a client's
	 * player (block effects such as an open exit door). Remove it with {@link #leave}.
	 */
	public static ServerPlayer player(GameTestHelper helper, ServerLevel level, double x, double y, double z) {
		MinecraftServer s = server(helper);
		// what the client QA plays with: render and simulation distance 6 (Qa.lightSettings)
		if (s.getPlayerList().getViewDistance() != 6) {
			s.getPlayerList().setViewDistance(6);
			s.getPlayerList().setSimulationDistance(6);
		}
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "headless"), false);
		ServerPlayer p = new ServerPlayer(s, level, cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		EmbeddedChannel channel = new EmbeddedChannel(connection);
		s.getPlayerList().placeNewPlayer(connection, p, cookie);
		p.setGameMode(GameType.SURVIVAL);
		p.teleportTo(level, x, y, z, Set.of(), 0, 0, false);
		// what a client does once it has joined: say it has loaded (until then the player can't be hurt) and take its
		// chunk tickets to where it stands (the server moves them on the client's movement packets)
		p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		p.level().getChunkSource().move(p);
		PLAYERS.put(p.connection, channel);
		return p;
	}

	/** A survival player standing on the floor at Level 0's spawn column. */
	public static ServerPlayer playerAtSpawn(GameTestHelper helper) {
		int[] spawn = Level0.spawnColumn(seed(helper));
		return player0(helper, spawn[0] + 0.5, spawn[1] + 0.5, 48);
	}

	/** A survival player on Level 0's floor at (x, z) (like the client QA's Level0Qa.tp), chunks within r generated. */
	public static ServerPlayer player0(GameTestHelper helper, double x, double z, int r) {
		ServerLevel l0 = level0(helper);
		loadChunks(l0, (int) Math.floor(x), (int) Math.floor(z), r);
		return player(helper, l0, x, standY(seed(helper), x, z), z);
	}

	/** Feet height on Level 0's floor at (x, z): half a block up on a step. */
	public static double standY(long seed, double x, double z) {
		Level0Layout l = new Level0Layout(seed);
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
		return l.floorY(bx, bz) + 1 + (l.step(bx, bz) ? 0.5 : 0);
	}

	/** Rejoin from the player data written on disconnect, retaining the same profile. */
	public static ServerPlayer rejoin(ServerPlayer old) {
		return rejoin(old, old.level().getServer().getPlayerList().loadPlayerData(old.nameAndId()).orElseThrow());
	}

	/** Join from an earlier save (e.g. after a crash). The old player must have left the server. */
	public static ServerPlayer rejoin(ServerPlayer old, CompoundTag saved) {
		var server = old.level().getServer();
		var list = server.getPlayerList();
		var cookie = CommonListenerCookie.createInitial(old.getGameProfile(), false);
		ServerPlayer player = new ServerPlayer(server, old.level(), cookie.gameProfile(), cookie.clientInformation());
		var input = TagValueInput.create(ProblemReporter.DISCARDING, old.level().registryAccess(), saved);
		player.load(input);
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		EmbeddedChannel channel = new EmbeddedChannel(connection);
		list.placeNewPlayer(connection, player, cookie);
		player.loadAndSpawnParentVehicle(input);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		player.level().getChunkSource().move(player);
		PLAYERS.put(player.connection, channel);
		return player;
	}

	public static void leave(ServerPlayer p) {
		// PlayerList.remove alone leaves Fabric tracking the open channel and skips disconnect callbacks.
		EmbeddedChannel channel = PLAYERS.remove(p.connection);
		if (channel == null) return;
		Connection connection = channel.pipeline().get(Connection.class);
		channel.flushOutbound();
		channel.finishAndReleaseAll();
		connection.handleDisconnection();
	}

	/** Generates (fully) every chunk within r blocks of (x, z) now. */
	public static void loadChunks(ServerLevel level, int x, int z, int r) {
		for (int cx = (x - r) >> 4; cx <= (x + r) >> 4; cx++)
			for (int cz = (z - r) >> 4; cz <= (z + r) >> 4; cz++) {
				var chunk = level.getChunk(cx, cz);
				// Some tests clear an arena before the first ticking pass. Load the crates first so their
				// pending loot doesn't get attached to the air or walls the tests put in their place.
				for (var pos : chunk.getBlockEntitiesPos()) chunk.getBlockEntity(pos);
			}
		settle(level);
	}

	/**
	 * Runs the chunk tasks queued on the main thread. A chunk that has just loaded is in the world (getChunk returns,
	 * hasChunkAt is true) but its entity sections only become visible in a task queued for later: until it runs, an
	 * entity spawned there is missing from getEntities. In the game that task runs before the next tick; a test that
	 * loads chunks and spawns in the same tick must run it first (loadChunks does).
	 */
	public static void settle(ServerLevel level) {
		while (level.getChunkSource().pollTask()) {}
	}
}
