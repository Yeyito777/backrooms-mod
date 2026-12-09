package com.yeyito.backrooms.gametest.server;

import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The hitbox audit's game side (docs/TESTING.md, "Hitbox audit"): every registered block state, vanilla and ours, with
 * what a player bumps into (collision) and what the crosshair outlines (outline), as boxes in pixels (16 per block),
 * one JSON line each in build/shapes.jsonl. `cube check --shapes build/shapes.jsonl` compares them with the models.
 * The shapes are taken for a survival player standing inside the block (ThinWallBlock lets only players through;
 * scaffolding only holds up someone above it), with any random offset (flowers, bamboo) taken back out so they line up
 * with the model. walk_through: in the tag backrooms:walk_through (meant to be passable, the audit's opt-out for "walk
 * into"); solid_by_design: in backrooms:solid_by_design (collides beyond its model on purpose, the opt-out for
 * "invisible wall": a rack cell the shelf crawler walks on).
 */
public class HitboxDumpTests {
	public static final TagKey<Block> WALK_THROUGH = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("backrooms", "walk_through"));
	public static final TagKey<Block> SOLID_BY_DESIGN = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("backrooms", "solid_by_design"));

	/** Its own environment: it holds the server thread for a few seconds and must not reshuffle the default batches. */
	@GameTest(environment = "backrooms-gametest:hitbox")
	public void dump(GameTestHelper helper) {
		Checks c = new Checks(helper);
		// a survival player that never joins: other tests running alongside must not see an extra player
		ServerPlayer p = new ServerPlayer(Headless.server(helper), helper.getLevel(), new GameProfile(UUID.randomUUID(), "hitbox"), ClientInformation.createDefault());
		p.setPos(0.5, 200, 0.5);
		BlockPos pos = p.blockPosition();
		CollisionContext ctx = CollisionContext.of(p);
		Path out = Path.of(System.getProperty("backrooms.shapes.out", "shapes.jsonl"));
		int states = 0, errors = 0;
		try (Writer w = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
			w.write("{\"walk_through_tag\":\"" + WALK_THROUGH.location() + "\",\"solid_by_design_tag\":\"" + SOLID_BY_DESIGN.location() + "\"}\n");
			for (Block block : BuiltInRegistries.BLOCK) {
				String id = BuiltInRegistries.BLOCK.getKey(block).toString();
				for (BlockState s : block.getStateDefinition().getPossibleStates()) {
					StringBuilder b = new StringBuilder("{\"block\":\"").append(id).append("\",\"state\":\"").append(props(s)).append('"');
					try {
						VoxelShape col = s.getCollisionShape(EmptyBlockGetter.INSTANCE, pos, ctx), sel = s.getShape(EmptyBlockGetter.INSTANCE, pos, ctx);
						b.append(",\"collision\":").append(boxes(col, offset(s, pos, col, s.getCollisionShape(EmptyBlockGetter.INSTANCE, pos.east(), ctx))));
						b.append(",\"outline\":").append(boxes(sel, offset(s, pos, sel, s.getShape(EmptyBlockGetter.INSTANCE, pos.east(), ctx))));
					} catch (RuntimeException e) {
						errors++;
						b.append(",\"error\":\"").append(String.valueOf(e).replace("\\", "/").replace("\"", "'")).append('"');
					}
					b.append(",\"render\":\"").append(s.getRenderShape().name().toLowerCase(Locale.ROOT)).append('"');
					b.append(",\"walk_through\":").append(s.is(WALK_THROUGH));
					if (s.is(SOLID_BY_DESIGN)) b.append(",\"solid_by_design\":true");
					b.append("}\n");
					w.write(b.toString());
					states++;
				}
			}
		} catch (IOException e) {
			c.check(false, "hitbox: write " + out + ": " + e);
		}
		System.out.println("[headless] hitbox: " + states + " block states (" + errors + " shape errors) in " + out.toAbsolutePath());
		c.check(states > 20000, "hitbox: dumped every block state (" + states + ")");
		c.check(errors == 0, "hitbox: every state's shapes computed (" + errors + " threw)");
		c.done();
	}

	/**
	 * The random offset to take out of a shape: the state's offset at pos if the shape moves with it (bamboo, small
	 * flowers), none if it doesn't (tall flowers' full-block outline). The shape one block east has another offset.
	 */
	private static Vec3 offset(BlockState s, BlockPos pos, VoxelShape here, VoxelShape east) {
		if (!s.hasOffsetFunction() || here.isEmpty()) return Vec3.ZERO;
		Vec3 a = s.getOffset(pos), b = s.getOffset(pos.east());
		if (a.distanceToSqr(b) < 1e-9) return a;
		return here.toAabbs().equals(east.toAabbs()) ? Vec3.ZERO : a;
	}

	/** "k=v,k=v" from the state's toString, "Block{ns:id}[k=v,k=v]" */
	private static String props(BlockState s) {
		String t = s.toString();
		int i = t.indexOf('[');
		return i < 0 ? "" : t.substring(i + 1, t.length() - 1);
	}

	private static String boxes(VoxelShape shape, Vec3 off) {
		List<AABB> l = shape.toAabbs();
		StringBuilder b = new StringBuilder("[");
		for (AABB a : l) {
			if (b.length() > 1) b.append(',');
			b.append('[').append(px(a.minX - off.x)).append(',').append(px(a.minY - off.y)).append(',').append(px(a.minZ - off.z))
					.append(',').append(px(a.maxX - off.x)).append(',').append(px(a.maxY - off.y)).append(',').append(px(a.maxZ - off.z)).append(']');
		}
		return b.append(']').toString();
	}

	private static String px(double v) {
		double r = Math.round(v * 16 * 1000) / 1000.0;
		return r == Math.rint(r) ? Long.toString((long) r) : Double.toString(r);
	}
}
