package com.yeyito.backrooms.gametest.server;

import com.yeyito.backrooms.curio.Backpack;
import com.yeyito.backrooms.curio.CraftingPack;
import com.yeyito.backrooms.health.Body;
import com.yeyito.backrooms.health.BodyPart;
import com.yeyito.backrooms.health.Care;
import com.yeyito.backrooms.health.Carry;
import com.yeyito.backrooms.health.Corpses;
import com.yeyito.backrooms.health.Health;
import com.yeyito.backrooms.health.Part;
import com.yeyito.backrooms.health.Treatment;
import com.yeyito.backrooms.inventory.PlayerStorage;
import com.yeyito.backrooms.item.BackroomsItems;
import com.yeyito.backrooms.player.Vitals;
import com.yeyito.backrooms.sleep.Sleep;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * Looking after each other (health/Care, Carry, Corpses; design/health/CARE.md): treating another player, who can be
 * treated how, panic, carrying, bodies, CPR and coming back. Two stand-in players on the flat test overworld, far from
 * anything else, in their own environment (no mobs).
 */
public class CareTests {
	private static final String ENV = "backrooms-gametest:care";

	/** Two players a step apart at (x, z) on the flat overworld. */
	private static ServerPlayer[] pair(GameTestHelper helper, int x, int z) {
		ServerLevel level = helper.getLevel();
		Headless.loadChunks(level, x, z, 24);
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		ServerPlayer a = Headless.player(helper, level, x + 0.5, y, z + 0.5);
		ServerPlayer b = Headless.player(helper, level, x + 1.7, y, z + 0.5);
		a.setYRot(-90);
		return new ServerPlayer[]{a, b};
	}

	private static Treatment.Treat treat(BodyPart part, int action, Item item, float amount, int count, ServerPlayer target) {
		return new Treatment.Treat(part.ordinal(), action, BuiltInRegistries.ITEM.getKey(item), amount, count, target.getId());
	}

	/** Deep burns weep (Part.weep): a body burnt only in places loses blood to it and can die of it, named burns. */
	@GameTest(environment = ENV, maxTicks = 300)
	public void burnsWeep(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3400, 3000);
		ServerPlayer a = p[0];
		Body b = Health.body(a);
		BodyPart[] burnt = {BodyPart.TORSO, BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM};
		for (BodyPart bp : burnt) b.part(bp).burn = 100;
		float[] before = {b.blood};
		new Steps(helper, c)
				.idle(200)
				.then(() -> {
					float lost = before[0] - Health.body(a).blood;
					// 0.18 L a minute over 10 s = 0.03 L (the burns heal a little meanwhile)
					c.check(lost > 0.02f && lost < 0.04f, "burns: three parts burnt through weep ~0.18 L a minute (" + lost + " L in 10 s)");
					Part torso = Health.body(a).part(BodyPart.TORSO);
					c.check(torso.weep() > 0.05f && Health.body(a).part(BodyPart.HEAD).weep() == 0, "burns: only deep burns weep");
					Health.body(a).blood = Body.BLOOD_LETHAL + 0.0005f;
				})
				.waitFor(40, () -> !a.isAlive(), any -> {
					c.check(!a.isAlive(), "burns: weeping down to the lethal line kills");
					c.check(a.getLastDamageSource() != null && a.getLastDamageSource().is(Health.BURNED),
							"burns: and the death is burns, not bleeding out (" + (a.getLastDamageSource() == null ? "none" : a.getLastDamageSource().typeHolder().getRegisteredName()) + ")");
				})
				.run(() -> leaveOnline(p));
	}

	@GameTest(environment = ENV, maxTicks = 200)
	public void treatOthers(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3000, 3000);
		ServerPlayer a = p[0], b = p[1];
		Part arm = Health.body(b).part(BodyPart.LEFT_ARM);
		arm.bleed = 0.12f;
		arm.skin = 40;
		a.getInventory().add(new ItemStack(BackroomsItems.BANDAGE, 2));
		a.getInventory().add(new ItemStack(BackroomsItems.PAINKILLERS, 2));
		a.getInventory().add(new ItemStack(BackroomsItems.ADRENALINE, 1));
		Treatment.receive(a, treat(BodyPart.LEFT_ARM, Treatment.WRAP, BackroomsItems.BANDAGE, 1, 0, b));
		c.check(Health.body(b).part(BodyPart.LEFT_ARM).dressing > 0.9f, "care: a bandage wrapped by someone else dresses their arm");
		c.check(Health.body(a).part(BodyPart.LEFT_ARM).dressing == 0, "care: ... not the one wrapping");
		c.check(count(a, BackroomsItems.BANDAGE) == 1, "care: the bandage comes out of the one wrapping's bag");

		// out of reach: nothing happens
		Body bb = Health.body(b);
		bb.part(BodyPart.RIGHT_ARM).bleed = 0.1f;
		b.teleportTo(b.getX() + 8, b.getY(), b.getZ());
		Treatment.receive(a, treat(BodyPart.RIGHT_ARM, Treatment.WRAP, BackroomsItems.BANDAGE, 1, 0, b));
		c.check(Health.body(b).part(BodyPart.RIGHT_ARM).dressing == 0 && count(a, BackroomsItems.BANDAGE) == 1, "care: out of reach, nothing is done");
		b.teleportTo(a.getX() + 1.2, a.getY(), a.getZ());

		// someone out cold can't swallow pills; a shot of adrenaline goes in and brings them round
		bb.unconscious = true;
		bb.conscious = 0.01f;
		Treatment.receive(a, treat(BodyPart.TORSO, Treatment.DRUG, BackroomsItems.PAINKILLERS, 1, 0, b));
		c.check(Health.body(b).painkillers == 0 && count(a, BackroomsItems.PAINKILLERS) == 2, "care: pills refused for someone passed out");
		Treatment.receive(a, treat(BodyPart.TORSO, Treatment.DRUG, BackroomsItems.ADRENALINE, 1, 0, b));
		c.check(Health.body(b).adrenaline > 0 && Health.body(b).conscious >= 0.85f, "care: adrenaline into someone passed out brings them round");

		// a dislocation set by someone in pain is refused; the patient's pain doesn't stop the one setting it
		bb.unconscious = false;
		bb.part(BodyPart.RIGHT_LEG).bone = Part.DISLOCATED;
		bb.part(BodyPart.TORSO).acute = 100;
		c.check(Treatment.refusal(bb, BodyPart.RIGHT_LEG, Treatment.SET, ItemStack.EMPTY, com.yeyito.backrooms.health.Patient.AWAKE, 0) == null,
				"care: a patient in agony can still have a joint set by someone else");
		c.check(Treatment.refusal(bb, BodyPart.RIGHT_LEG, Treatment.SET, ItemStack.EMPTY, com.yeyito.backrooms.health.Patient.AWAKE, 90) != null,
				"care: ... but not by someone in agony themselves");
		c.check(Treatment.refusal(bb, BodyPart.TORSO, Treatment.CPR, ItemStack.EMPTY, com.yeyito.backrooms.health.Patient.AWAKE, 0) != null,
				"care: no CPR on a beating heart");
		Headless.leave(a);
		Headless.leave(b);
		c.done();
	}

	@GameTest(environment = ENV, maxTicks = 200)
	public void panic(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3100, 3000);
		ServerPlayer b = p[1];
		Body bb = Health.body(b);
		c.check(Care.panic(b, bb) < 0.1f, "panic: someone fine is calm");
		bb.part(BodyPart.LEFT_LEG).acute = 80;
		Vitals.setSanity(b, 0.2f);
		float panicked = Care.panic(b, bb);
		c.check(panicked > 0.6f, "panic: pain and a slipping mind make a patient panic (" + panicked + ")");
		bb.unconscious = true;
		c.check(Care.panic(b, bb) == 0, "panic: someone out cold lies still");
		Headless.leave(p[0]);
		Headless.leave(b);
		c.done();
	}

	@GameTest(environment = ENV, maxTicks = 400)
	public void carry(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3200, 3000);
		ServerPlayer a = p[0], b = p[1];
		c.check(!Carry.lift(a, b), "carry: someone on their feet can't be lifted");
		Body bb = Health.body(b);
		bb.unconscious = true;
		bb.conscious = 0;
		c.check(Carry.lift(a, b) && b.getVehicle() == a && Carry.carried(a) == b, "carry: someone passed out goes over your shoulder");
		c.check(!Carry.lift(p[0], b), "carry: ... and can't be lifted twice");
		Steps steps = new Steps(helper, c);
		steps.idle(12).then(() -> {
			c.check(a.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) < 0.1 * 0.8,
					"carry: carrying someone slows you");
			c.check(b.getVehicle() == a, "carry: someone out cold stays on (" + b.getVehicle() + ")");
			b.setShiftKeyDown(true);
		}).idle(3).then(() -> {
			c.check(b.getVehicle() == a, "carry: someone out cold can't get themselves down");
			b.setShiftKeyDown(false);
			Carry.setDown(a);
			c.check(b.getVehicle() == null && !Carry.carrying(a), "carry: set down");
			c.check(b.distanceTo(a) < 2, "carry: set down just in front");
			// asleep counts too; then the carrier passing out drops them
			bb.unconscious = false;
			bb.conscious = 1;
			Sleep.rest(b).fatigue = 0.8f;
			Sleep.start(b, null, true);
			c.check(Carry.lift(a, b), "carry: someone asleep can be lifted");
			Health.body(a).unconscious = true;
		}).idle(3).then(() -> {
			c.check(b.getVehicle() == null, "carry: a carrier who passes out drops them");
			Health.body(a).unconscious = false;
			Health.body(a).conscious = 1;
		});
		steps.run(() -> {
			Headless.leave(a);
			Headless.leave(b);
		});
	}

	@GameTest(environment = ENV, maxTicks = 400)
	public void body(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3300, 3000);
		ServerPlayer a = p[0], b = p[1];
		ServerLevel level = helper.getLevel();
		b.getInventory().setItem(3, new ItemStack(BackroomsItems.BANDAGE, 4));
		b.getInventory().setItem(39, new ItemStack(Items.LEATHER_HELMET));
		Health.body(b).part(BodyPart.TORSO).bleed = 0.3f;
		Health.kill(b, Health.HEART);
		Mannequin[] corpse = {null};
		Steps steps = new Steps(helper, c);
		steps.waitFor(20, () -> (corpse[0] = find(level, b)) != null, ok -> c.check(ok, "body: a player who dies leaves a body"));
		steps.then(() -> {
			Mannequin m = corpse[0];
			Corpses.Data d = Corpses.data(m);
			c.check(d != null && d.cause.equals("heart") && !d.beyond(), "body: it knows what killed them, and it can still be undone (" + (d == null ? "" : d.cause) + ")");
			c.check(d != null && d.body.part(BodyPart.TORSO).bleed > 0.2f, "body: it has their wounds");
			List<Corpses.Kept> kept = m.getAttachedOrElse(Corpses.ITEMS, List.of());
			c.check(kept.stream().anyMatch(k -> k.slot() == 3 && k.stack().is(BackroomsItems.BANDAGE)), "body: it holds what they carried");
			c.check(m.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.LEATHER_HELMET), "body: it wears their armour");
			c.check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(b.blockPosition()).inflate(4)).isEmpty(),
					"body: nothing is scattered on the floor");
			// dress the body, carry it, set it down
			a.getInventory().add(new ItemStack(BackroomsItems.BANDAGE, 1));
			Treatment.receive(a, new Treatment.Treat(BodyPart.TORSO.ordinal(), Treatment.WRAP, BuiltInRegistries.ITEM.getKey(BackroomsItems.BANDAGE), 1, 0, m.getId()));
			c.check(Corpses.body(m).part(BodyPart.TORSO).dressing > 0.9f, "body: its wounds can be dressed");
			c.check(Carry.lift(a, m) && m.getVehicle() == a, "body: it can be carried");
		}).idle(5).then(() -> {
			Mannequin m = corpse[0];
			Carry.setDown(a);
			c.check(m.getVehicle() == null && m.getPose() == net.minecraft.world.entity.Pose.SLEEPING && m.getBbWidth() > 1, "body: set down, it lies flat again (" + m.getPose() + " " + m.getBbWidth() + " " + m.getVehicle() + ")");
			// CPR odds: a heart death in the window has a chance; one that bled out has none until it has blood
			Corpses.Data d = Corpses.data(m);
			c.check(Corpses.chance(d, 1) > 0.3f, "body: good CPR on a fresh heart death has a fair chance per cycle");
			Corpses.Data bled = d.copy();
			bled.cause = "bleed";
			bled.body.blood = Body.BLOOD_LETHAL;
			c.check(Corpses.chance(bled, 1) == 0, "body: a body that bled out can't be started without blood");
			bled.body.blood = Body.BLOOD_LETHAL + 0.75f;
			c.check(Corpses.chance(bled, 1) > 0.3f, "body: ... after two blood bags it can");
			Corpses.Data head = d.copy();
			head.cause = "head";
			c.check(Corpses.chance(head, 1) == 0, "body: a head that took too much can't be undone");
			Corpses.Data late = d.copy();
			late.clock = Corpses.WINDOW;
			late.gone = true;
			c.check(Corpses.chance(late, 1) == 0, "body: past the window it is just a body");
		}).then(() -> {
			// brought back: in survival where the body lay, out cold, with their things where they were
			Mannequin m = corpse[0];
			double x = m.getX(), z = m.getZ();
			ServerPlayer back = Corpses.revive(m);
			c.check(back != null, "body: CPR that starts the heart brings the player back");
			if (back != null) {
				c.check(back.isAlive() && back.gameMode() == GameType.SURVIVAL, "body: ... alive, in survival");
				c.check(Math.abs(back.getX() - x) < 0.5 && Math.abs(back.getZ() - z) < 0.5, "body: ... where the body lay");
				c.check(Health.body(back).unconscious && Health.body(back).organs[Body.HEART] > 0, "body: ... out cold, the heart going");
				c.check(back.getInventory().getItem(3).is(BackroomsItems.BANDAGE) && back.getInventory().getItem(39).is(Items.LEATHER_HELMET),
						"body: ... with their things back where they were");
				c.check(Health.body(back).part(BodyPart.TORSO).dressing > 0.9f, "body: ... with the dressing put on the body");
				c.check(m.isRemoved(), "body: the body is gone");
				Headless.leave(back);
			}
		});
		steps.run(() -> {
			Headless.leave(a);
			if (!b.isRemoved()) Headless.leave(b);
		});
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void carriedDies(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3400, 3000);
		ServerPlayer a = p[0], b = p[1];
		ServerLevel level = helper.getLevel();
		Health.body(b).unconscious = true;
		Carry.lift(a, b);
		Health.kill(b, Health.BLED_OUT);
		Steps steps = new Steps(helper, c);
		steps.waitFor(20, () -> find(level, b) != null, ok -> c.check(ok, "carried: dying on a shoulder still leaves a body"));
		steps.then(() -> {
			Mannequin m = find(level, b);
			c.check(m != null && m.getVehicle() == a, "carried: ... still on the shoulder");
		});
		steps.run(() -> {
			Carry.setDown(a);
			Headless.leave(a);
			Headless.leave(b);
		});
	}

	/** CPR through the treatment packets: cycles of thirty good pushes and two breaths start a fresh heart death. */
	@GameTest(environment = ENV, maxTicks = 300)
	public void cpr(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3500, 3000);
		ServerPlayer a = p[0], b = p[1];
		ServerLevel level = helper.getLevel();
		Health.kill(b, Health.HEART);
		Steps steps = new Steps(helper, c);
		steps.waitFor(20, () -> find(level, b) != null, ok -> c.check(ok, "cpr: a body"));
		steps.then(() -> {
			Mannequin m = find(level, b);
			float before = Sleep.rest(a).fatigue;
			int cycles = 0;
			while (!m.isRemoved() && cycles < 60) {
				for (int i = 0; i < 3; i++) Treatment.receive(a, new Treatment.Treat(BodyPart.TORSO.ordinal(), Treatment.CPR, BuiltInRegistries.ITEM.getKey(Items.AIR), 1, 10, m.getId()));
				Treatment.receive(a, new Treatment.Treat(BodyPart.TORSO.ordinal(), Treatment.CPR, BuiltInRegistries.ITEM.getKey(Items.AIR), 1, 0, m.getId()));
				cycles++;
			}
			c.check(m.isRemoved(), "cpr: good cycles start the heart (" + cycles + " cycles)");
			c.check(Sleep.rest(a).fatigue > before, "cpr: it tires the one doing it");
			ServerPlayer back = Headless.server(helper).getPlayerList().getPlayer(b.getUUID());
			c.check(back != null && back.isAlive() && Health.body(back).unconscious, "cpr: they're back, out cold");
			if (back != null) Headless.leave(back);
		});
		steps.run(() -> Headless.leave(a));
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void cprClock(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3600, 3000);
		ServerPlayer a = p[0], b = p[1];
		Health.kill(b, Health.HEART);
		Mannequin m = find(helper.getLevel(), b);
		int[] clock = {0};
		Steps steps = new Steps(helper, c);
		steps.idle(2).then(() -> clock[0] = Corpses.data(m).clock).idle(20).then(() -> {
			Corpses.Data d = Corpses.data(m);
			c.check(d.clock - clock[0] == 20, "cpr: without help the clock runs in real ticks (" + (d.clock - clock[0]) + ")");
			clock[0] = d.clock;
		});
		// One compression every eleven ticks (110/min). The clock slows fivefold until help stops.
		for (int i = 0; i < 10; i++) {
			steps.then(() -> Treatment.receive(a, new Treatment.Treat(BodyPart.TORSO.ordinal(), Treatment.CPR,
					BuiltInRegistries.ITEM.getKey(Items.AIR), 1, 1, m.getId()))).idle(11);
		}
		steps.then(() -> {
			int elapsed = Corpses.data(m).clock - clock[0];
			c.check(elapsed == 22, "cpr: regular compressions slow the clock to one fifth (" + elapsed + ")");
		}).idle(60).then(() -> {
			Corpses.data(m).clock = Corpses.WINDOW - 10;
		}).idle(10).then(() -> {
			c.check(Corpses.data(m).beyond(), "cpr: after help stops, the last ten ticks take ten ticks");
		}).run(() -> {
			m.discard();
			Headless.leave(a);
			Headless.leave(b);
		});
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void cprReload(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3700, 3000);
		ServerLevel level = helper.getLevel();
		Health.kill(p[1], Health.HEART);
		Mannequin m = find(level, p[1]);
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
		new Steps(helper, c).idle(5).then(() -> {
			Corpses.data(m).clock = Corpses.WINDOW - 10;
			c.check(m.save(out), "cpr: a body can be saved");
			m.discard();
		}).idle(20).then(() -> {
			Mannequin loaded = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.LOAD);
			loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
			level.addFreshEntity(loaded);
			c.check(Corpses.data(loaded).beyond(), "cpr: time in an unloaded chunk counts toward the six-minute window");
			loaded.discard();
		}).run(() -> {
			Headless.leave(p[0]);
			Headless.leave(p[1]);
		});
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void cprConnection(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3800, 3000);
		ServerPlayer a = p[0], b = p[1];
		Health.kill(b, Health.HEART);
		Mannequin m = find(helper.getLevel(), b);
		var connection = b.connection;
		// Stay on the death screen through the end of the death animation.
		new Steps(helper, c).idle(30).then(() -> {
			ServerPlayer back = Corpses.revive(m);
			c.check(back != null && connection.getPlayer() == back && connection.getPlayer().isAlive(),
					"cpr: the existing connection controls the revived player");
			c.check(!connection.hasClientLoaded(), "cpr: the client loads the new player just as on a normal respawn");
			connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			c.check(connection.hasClientLoaded(), "cpr: the revived player can resume play");
			c.check(Corpses.revive(m) == null, "cpr: the same body cannot be revived twice");
		}).run(() -> {
			Headless.leave(a);
			Headless.leave(Headless.server(helper).getPlayerList().getPlayer(b.getUUID()));
		});
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void cprSpectator(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 3900, 3000);
		ServerPlayer a = p[0], b = p[1];
		Health.kill(b, Health.HEART);
		Mannequin m = find(helper.getLevel(), b);
		var connection = b.connection;
		connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
		ServerPlayer spectator = connection.getPlayer();
		c.check(spectator.isSpectator(), "cpr: leaving the death screen still means spectating");
		connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		c.check(Carry.lift(a, m), "cpr: carrying the spectator's body");
		ServerPlayer back = Corpses.revive(m);
		c.check(back == spectator && Health.active(spectator) && spectator.getVehicle() == a,
				"cpr: a spectator wakes on the shoulder in survival");
		Headless.leave(a);
		Headless.leave(spectator);
		c.done();
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void carrySave(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 4000, 3000);
		ServerPlayer carrier = p[0], owner = p[1];
		ServerLevel level = helper.getLevel();
		owner.getInventory().setItem(7, new ItemStack(Items.ECHO_SHARD));
		Health.kill(owner, Health.HEART);
		Mannequin m = find(level, owner);
		c.check(Carry.lift(carrier, m), "carry save: lifted body");
		new Steps(helper, c).idle(8).then(() -> {
			// Autosave followed by a crash: no orderly disconnect to put the body down.
			TagValueOutput player = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
			carrier.saveWithoutId(player);
			c.check(!player.buildResult().contains("Passengers"), "carry save: the body isn't buried in unread player passengers");
			TagValueOutput chunk = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
			boolean saved = m.shouldBeSaved() && m.save(chunk);
			c.check(saved, "carry save: chunk storage saves the body even on a shoulder");
			c.check(m.getVehicle() == carrier, "carry save: autosave leaves the carry in progress");
			if (!saved) return;
			m.discard();
			Mannequin loaded = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.LOAD);
			loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), chunk.buildResult()));
			level.addFreshEntity(loaded);
			c.check(loaded.position().distanceTo(carrier.position()) < 0.01 && loaded.getBbWidth() > 1,
					"carry save: a restart lays the body flat at the carrier's feet");
			c.check(Corpses.data(loaded).owner.equals(owner.getUUID()) && loaded.getAttached(Corpses.ITEMS).getFirst().stack().is(Items.ECHO_SHARD),
					"carry save: owner and belongings survived the restart");
			ServerPlayer back = Corpses.revive(loaded);
			c.check(back != null && count(back, Items.ECHO_SHARD) == 1, "carry save: the restored body still belongs to this death");
		}).run(() -> {
			m.discard();
			leaveOnline(p);
		});
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void searchUnload(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 4100, 3000);
		ServerPlayer a = p[0], b = p[1];
		b.getInventory().setItem(1, new ItemStack(Items.LEATHER_BOOTS));
		Health.kill(b, Health.HEART);
		Mannequin m = find(helper.getLevel(), b);
		Corpses.search(a, m);
		var grid = ((ChestMenu) a.containerMenu).getContainer();
		c.check(grid.stillValid(a) && grid.getItem(0).is(Items.LEATHER_BOOTS), "search: the body holds the boots");
		Health.body(a).unconscious = true;
		c.check(!grid.stillValid(a), "search: passing out ends a search");
		a.closeContainer();
		Corpses.search(a, m);
		c.check(a.containerMenu == a.inventoryMenu, "search: someone out cold cannot reopen the grid");
		Health.body(a).unconscious = false;
		m.discard();
		c.check(!grid.stillValid(a), "search: removing a body invalidates the menu");
		grid.clearContent();
		c.check(!m.getAttached(Corpses.ITEMS).isEmpty(), "search: an obsolete grid can no longer write to an unloaded body");
		Headless.leave(a);
		Headless.leave(b);
		c.done();
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void searchFull(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 4200, 3000);
		ServerPlayer a = p[0], b = p[1];
		var inv = b.getInventory();
		// Fill only the actual doll slots with items each accepts, including armour, offhand and gear.
		for (var s : b.inventoryMenu.slots) {
			if (s.container != inv) continue;
			ItemStack item = new ItemStack(switch (s.getContainerSlot()) {
				case 36 -> Items.LEATHER_BOOTS;
				case 37 -> Items.LEATHER_LEGGINGS;
				case 38 -> Items.LEATHER_CHESTPLATE;
				case 39 -> Items.LEATHER_HELMET;
				case 40 -> Items.SHIELD;
				case PlayerStorage.LIGHT -> Items.TORCH;
				case PlayerStorage.BACKPACK -> BackroomsItems.BACKPACK;
				case PlayerStorage.CHARM -> Items.ECHO_SHARD;
				default -> Items.PAPER;
			});
			if (s.mayPlace(item)) s.set(item);
		}
		new Backpack.Worn(inv).setItem(90, new ItemStack(Items.DIAMOND, 4));
		int stacks = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) if (!inv.getItem(i).isEmpty()) stacks++;
		c.check(stacks == 56, "search: the doll holds 56 separate stacks (" + stacks + ")");
		Health.kill(b, Health.HEART);
		Mannequin m = find(helper.getLevel(), b);
		c.check(m.getAttached(Corpses.ITEMS).size() == 56, "search: a full inventory fits on the body");
		c.check(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(b.blockPosition()).inflate(4)).isEmpty(),
				"search: the pack and charm do not spill onto the floor");
		Corpses.search(a, m);
		var grid = ((ChestMenu) a.containerMenu).getContainer();
		a.containerMenu.quickMoveStack(a, 0);
		a.containerMenu.quickMoveStack(a, 1);
		c.check(count(a, Items.PAPER) == 2 && grid.getItem(0).isEmpty() && grid.getItem(1).isEmpty(),
				"search: shift-clicks finish before the newly freed slots refill");
		c.check(m.getAttached(Corpses.ITEMS).size() == 54, "search: a save before refilling loses nothing");
		new Steps(helper, c).waitFor(5, () -> grid.getItem(0).is(BackroomsItems.BACKPACK) && grid.getItem(1).is(Items.ECHO_SHARD),
				ok -> c.check(ok, "search: the rest of the gear becomes searchable")).then(() -> {
			a.containerMenu.quickMoveStack(a, 1);
			ServerPlayer back = Corpses.revive(m);
			c.check(count(a, Items.ECHO_SHARD) == 1 && count(back, Items.ECHO_SHARD) == 0 && count(back, Items.PAPER) == 46,
					"search: the looted charm and paper stay taken");
			c.check(back.getInventory().getItem(PlayerStorage.BACKPACK).is(BackroomsItems.BACKPACK)
					&& new Backpack.Worn(back.getInventory()).getItem(90).getCount() == 4,
					"search: the worn pack returns intact to its original slot");
			c.check(!grid.stillValid(a) && grid.isEmpty(), "search: revival invalidates and empties the shared grid");
		}).run(() -> {
			Headless.leave(a);
			Headless.leave(Headless.server(helper).getPlayerList().getPlayer(b.getUUID()));
		});
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void deathMenu(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 4300, 3000);
		ServerPlayer a = p[0], b = p[1];
		a.inventoryMenu.setCarried(new ItemStack(BackroomsItems.BANDAGE, 4));
		Health.kill(a, Health.HEART);
		Mannequin body = find(helper.getLevel(), a);
		c.check(a.inventoryMenu.getCarried().isEmpty() && body.getAttached(Corpses.ITEMS).stream()
				.anyMatch(k -> k.stack().is(BackroomsItems.BANDAGE) && k.stack().getCount() == 4),
				"body: a stack held on the inventory cursor goes to the body");
		b.getInventory().setItem(PlayerStorage.BACKPACK, new ItemStack(BackroomsItems.CRAFTING_BACKPACK));
		b.getInventory().setItem(0, new ItemStack(Items.GOLD_INGOT));
		CraftingPack.open(b);
		var crafting = b.containerMenu;
		crafting.getSlot(1).set(new ItemStack(Items.OAK_LOG, 2));
		crafting.setCarried(new ItemStack(Items.IRON_INGOT, 3));
		Health.kill(b, Health.HEART);
		Mannequin other = find(helper.getLevel(), b);
		c.check(b.containerMenu == b.inventoryMenu && crafting.getCarried().isEmpty() && !crafting.getSlot(1).hasItem(),
				"body: death closes the workbench and clears the cursor and ingredients");
		b.doCloseContainer();   // a late close from the client must return nothing to the dead player
		c.check(b.getInventory().isEmpty(), "body: nothing left behind when the dead player closes their menu");
		ServerPlayer back = Corpses.revive(other);
		c.check(count(back, Items.OAK_LOG) == 2 && count(back, Items.IRON_INGOT) == 3 && count(back, Items.OAK_PLANKS) == 0,
				"body: CPR restores ingredients and cursor once, without the crafting result");
		c.check(back.getInventory().getItem(0).is(Items.GOLD_INGOT) && CraftingPack.worn(back),
				"body: the crafting pack and hotbar return to their slots");
		body.discard();
		Headless.leave(a);
		Headless.leave(back);
		c.done();
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void carryDisconnect(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 4400, 3000);
		ServerPlayer carrier = p[0], rider = p[1];
		Health.body(rider).unconscious = true;
		Health.body(rider).conscious = 0;
		rider.getInventory().setItem(8, new ItemStack(Items.DIAMOND, 5));
		c.check(Carry.lift(carrier, rider), "disconnect: lifted the player");
		new Steps(helper, c).idle(8).then(() -> {
			TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, rider.level().registryAccess());
			rider.saveWithoutId(out);
			var saved = TagValueInput.create(ProblemReporter.DISCARDING, rider.level().registryAccess(), out.buildResult());
			var pos = saved.read("Pos", net.minecraft.world.phys.Vec3.CODEC).orElseThrow();
			c.check(pos.distanceTo(carrier.position()) < 0.01, "disconnect: autosave records the rider at the carrier's feet");
			// Real disconnect calls disconnect (ejecting passengers) before PlayerList.remove.
			carrier.disconnect();
			Headless.leave(carrier);
			c.check(!rider.isPassenger() && Math.abs(rider.getY() - carrier.getY()) < 0.01,
					"disconnect: losing the carrier puts an unconscious friend on the ground (" + (rider.getY() - carrier.getY()) + ")");
			ServerPlayer again = Headless.rejoin(carrier);
			c.check(Carry.lift(again, rider), "disconnect: the returning carrier can lift them again");
			rider.disconnect();
			Headless.leave(rider);
			c.check(!again.isRemoved() && !Carry.carrying(again), "disconnect: losing the rider leaves the carrier in the game");
			ServerPlayer friend = Headless.rejoin(rider);
			c.check(!friend.isPassenger() && Health.body(friend).unconscious && count(friend, Items.DIAMOND) == 5,
					"disconnect: the rider rejoins on the ground with health and gear");
		}).run(() -> leaveOnline(p));
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void bodyDisconnect(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 4500, 3000);
		ServerPlayer a = p[0], b = p[1];
		b.getInventory().setItem(6, new ItemStack(Items.EMERALD, 3));
		Health.kill(b, Health.HEART);
		Mannequin m = find(helper.getLevel(), b);
		c.check(Carry.lift(a, m), "disconnect: lifted the body");
		new Steps(helper, c).idle(8).then(() -> {
			a.disconnect();
			Headless.leave(a);
			c.check(!m.isPassenger() && Math.abs(m.getY() - a.getY()) < 0.01 && m.getBbWidth() > 1,
					"disconnect: losing the carrier lays the body on the ground (" + (m.getY() - a.getY()) + ")");
			b.disconnect();
			Headless.leave(b);
			c.check(Corpses.revive(m) == null && !m.isRemoved(), "disconnect: the owner must be online to revive");
			ServerPlayer owner = Headless.rejoin(b);
			c.check(!Health.active(owner) && count(owner, Items.EMERALD) == 0, "disconnect: logging back in does not undo death");
			ServerPlayer back = Corpses.revive(m);
			c.check(back != null && back.connection.getPlayer() == back && count(back, Items.EMERALD) == 3,
					"disconnect: the returning owner can be revived with the gear on the body");
		}).run(() -> leaveOnline(p));
	}

	private static void leaveOnline(ServerPlayer[] players) {
		for (ServerPlayer old : players) {
			ServerPlayer now = old.level().getServer().getPlayerList().getPlayer(old.getUUID());
			if (now != null) Headless.leave(now);
		}
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void organDeaths(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 4600, 3000);
		ServerPlayer a = p[0], b = p[1];
		// The Boilerman scalds someone's lungs. Another player takes a drowning hit before the tick ends.
		Health.damageOrgan(Health.body(a), Body.LUNGS, 100, Health.BURNED);
		Health.sync(a);   // round-trip the body through its save layout
		Health.damageOrgan(Health.body(b), Body.LUNGS, 1, Health.BREATH);
		new Steps(helper, c).waitFor(10, () -> find(helper.getLevel(), a) != null, ok -> {
			Mannequin m = find(helper.getLevel(), a);
			c.check(ok && Corpses.data(m).cause.equals("burned") && Corpses.data(m).beyond(),
					"care: someone else's drowning hit cannot turn a fatal burn into a reversible death");
			if (m != null) m.discard();
		}).run(() -> leaveOnline(p));
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void searchGear(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 4800, 3000);
		ServerPlayer a = p[0], b = p[1];
		b.getInventory().setItem(PlayerStorage.LIGHT, new ItemStack(Items.TORCH));
		Health.kill(b, Health.HEART);
		Mannequin m = find(helper.getLevel(), b);
		a.getInventory().setItem(0, new ItemStack(Items.TORCH, 5));
		Corpses.search(a, m);
		a.containerMenu.quickMoveStack(a, 54 + 27);
		c.check(count(a, Items.TORCH) == 0, "search: donated five torches to the body's one");
		ServerPlayer back = Corpses.revive(m);
		c.check(count(back, Items.TORCH) == 6 && back.getInventory().getItem(PlayerStorage.LIGHT).getCount() == 1,
				"search: one torch stays equipped, extras go to the bag");
		leaveOnline(p);
		c.done();
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void sawResume(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 4900, 3000);
		ServerPlayer a = p[0], b = p[1];
		ItemStack blade = new ItemStack(Items.IRON_SWORD);
		a.getInventory().setItem(0, blade);
		Treatment.receive(a, treat(BodyPart.RIGHT_ARM, Treatment.SAW, Items.IRON_SWORD, 0.92f, 0, b));
		b.disconnect();
		Headless.leave(b);
		b = Headless.rejoin(b);
		Part arm = Health.body(b).part(BodyPart.RIGHT_ARM);
		c.check(!arm.lost() && arm.saw == 0.92f, "care: interrupted sawing keeps partial progress");
		int damage = blade.getDamageValue();
		// Minigame.finish sends a full completion when the last stroke is less than the reporting step.
		Treatment.receive(a, treat(BodyPart.RIGHT_ARM, Treatment.SAW, Items.IRON_SWORD, 1, 0, b));
		c.check(arm.lost() && blade.getDamageValue() == damage + 1, "care: finishing only spends the remaining blade wear");
		c.check(arm.bleed == 0.35f, "care: finishing does not count earlier cuts twice");
		leaveOnline(p);
		c.done();
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void overlappingTreatments(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 5000, 3000);
		ServerPlayer a = p[0], b = p[1];
		for (ServerPlayer doer : p) {
			doer.getInventory().setItem(0, new ItemStack(BackroomsItems.PEG_LEG));
			doer.getInventory().setItem(1, new ItemStack(BackroomsItems.TOURNIQUET));
		}
		Part leg = Health.body(b).part(BodyPart.LEFT_LEG);
		leg.bone = Part.LOST;
		Part arm = Health.body(b).part(BodyPart.RIGHT_ARM);
		arm.bleed = 0.3f;
		// A friend and the patient have the same old card open, finish fitting, then both try to take it off.
		for (int direction : new int[]{1, -1}) {
			for (ServerPlayer doer : p) {
				Treatment.receive(doer, treat(BodyPart.LEFT_LEG, Treatment.FIT, BackroomsItems.PEG_LEG, 1, direction, b));
				Treatment.receive(doer, treat(BodyPart.RIGHT_ARM, Treatment.TOURNIQUET, BackroomsItems.TOURNIQUET, 1, direction, b));
			}
			c.check(leg.peg == (direction > 0) && count(b, BackroomsItems.PEG_LEG) == 1, "care: overlapping peg actions cannot undo one another (" + direction + ")");
			c.check((arm.tourniquet > 0) == (direction > 0) && count(b, BackroomsItems.TOURNIQUET) == 1,
					"care: overlapping tourniquet actions cannot undo one another (" + direction + ")");
		}
		c.check(count(a, BackroomsItems.PEG_LEG) == 1 && count(a, BackroomsItems.TOURNIQUET) == 1,
				"care: taking them off returns both items once");
		for (int i = 0; i < 2; i++) {
			Treatment.receive(a, treat(BodyPart.LEFT_LEG, Treatment.FIT, BackroomsItems.PEG_LEG, 1, 0, b));
			Treatment.receive(a, treat(BodyPart.RIGHT_ARM, Treatment.TOURNIQUET, BackroomsItems.TOURNIQUET, 1, 0, b));
			c.check(leg.peg == (i == 0) && (arm.tourniquet > 0) == (i == 0), "care: old clients still toggle both treatments (" + i + ")");
		}
		leaveOnline(p);
		c.done();
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void cprParallel(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 5100, 3000);
		ServerPlayer a = p[0], owner = p[1];
		ServerPlayer other = Headless.player(helper, helper.getLevel(), a.getX(), a.getY(), a.getZ() + 1);
		Health.kill(owner, Health.HEART);
		Mannequin m = find(helper.getLevel(), owner);
		var air = BuiltInRegistries.ITEM.getKey(Items.AIR);
		// Two simultaneous minigames, using the original ten-push packets.
		for (int i = 0; i < 3; i++) {
			Treatment.receive(a, new Treatment.Treat(BodyPart.TORSO.ordinal(), Treatment.CPR, air, 1, 10, m.getId()));
			Treatment.receive(other, new Treatment.Treat(BodyPart.TORSO.ordinal(), Treatment.CPR, air, 0, 10, m.getId()));
		}
		var breaths = new Treatment.Treat(BodyPart.TORSO.ordinal(), Treatment.CPR, air, 1, 0, m.getId());
		// Pick a roll that wins a good cycle, so accidental success or failure cannot hide the mix-up.
		for (ServerPlayer doer : List.of(other, a)) {
			doer.getRandom().setSeed(4096);
			c.check(doer.getRandom().nextFloat() < 0.2f, "cpr: test roll can start the heart");
			doer.getRandom().setSeed(4096);
			Treatment.receive(doer, breaths);
			c.check(m.isRemoved() == (doer == a), "cpr: only the person who made good compressions starts the heart");
		}
		Headless.leave(other);
		leaveOnline(p);
		c.done();
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void cprLegacy(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 5200, 3000);
		ServerPlayer a = p[0], b = p[1];
		Body body = Health.body(b);
		body.part(BodyPart.LEFT_ARM).dressing = 1;
		body.part(BodyPart.LEFT_ARM).dressAge = 12;
		Health.kill(b, Health.HEART);
		Mannequin m = find(helper.getLevel(), b);
		// Re-create the original body record, without the later saved vitals, clock timestamp or part extension.
		var data = Corpses.data(m);
		data.clock = 400;
		var tag = Corpses.Data.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, data).getOrThrow().asCompound().orElseThrow();
		for (String key : List.of("food", "saturation", "thirst", "sanity", "fatigue", "last_tick")) tag.remove(key);
		var fields = tag.getListOrEmpty("body");
		while (fields.size() > 13 + 6 * 20) fields.removeLast();
		var old = Corpses.Data.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow();
		m.setAttached(Corpses.CORPSE, old);
		c.check(old.food == 20 && old.thirst == 20 && old.body.part(BodyPart.LEFT_ARM).dressed(), "cpr: original saves keep dressings and default missing vitals");
		new Steps(helper, c).idle(3).then(() -> {
			c.check(old.clock >= 401 && old.clock <= 403 && !old.beyond(), "cpr: an old save resumes from its saved clock");
			Treatment.receive(a, new Treatment.Treat(BodyPart.TORSO.ordinal(), Treatment.CPR, BuiltInRegistries.ITEM.getKey(Items.AIR), 1, 10, m.getId()));
		}).idle(110).then(() -> {
			c.check(old.clock >= 422 && old.clock <= 425, "cpr: legacy clients keep the clock slow between batches (" + old.clock + ")");
		}).run(() -> {
			m.discard();
			leaveOnline(p);
		});
	}

	@GameTest(environment = ENV, maxTicks = 300)
	public void cprOldBody(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerPlayer[] p = pair(helper, 5300, 3000);
		ServerLevel level = helper.getLevel();
		Health.kill(p[1], Health.HEART);
		Mannequin m = find(level, p[1]);
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
		m.save(out);
		ServerPlayer back = Corpses.revive(m);
		back.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		// Restore the older chunk save while keeping the newer player save.
		Mannequin old = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.LOAD);
		old.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
		level.addFreshEntity(old);
		c.check(Corpses.revive(old) == null, "cpr: a stale body cannot take over a living player");
		Health.kill(back, Health.HEAD);
		back.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
		ServerPlayer spectator = back.connection.getPlayer();
		c.check(spectator.isSpectator(), "cpr: the new head injury killed the player");
		spectator.disconnect();
		Headless.leave(spectator);
		ServerPlayer rejoined = Headless.rejoin(spectator);
		c.check(Corpses.revive(old) == null && rejoined.isSpectator(), "cpr: an old body cannot undo a later final death");
		old.discard();
		leaveOnline(p);
		c.done();
	}

	@GameTest(environment = ENV, maxTicks = 100)
	public void cprMultipleCauses(GameTestHelper helper) {
		Checks c = new Checks(helper);
		ServerLevel level = helper.getLevel();
		Headless.loadChunks(level, 5400, 3000, 24);
		String[] injuries = {"starvation", "sepsis", "burns", "scalded lungs", "drowning"};
		ServerPlayer[] p = new ServerPlayer[injuries.length];
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, 5400, 3000);
		for (int i = 0; i < p.length; i++) {
			p[i] = Headless.player(helper, level, 5400.5 + i * 2, y, 3000.5);
			Body b = Health.body(p[i]);
			b.blood = Body.BLOOD_LETHAL + 0.0001f;
			b.part(BodyPart.TORSO).bleed = 0.75f;
			switch (i) {
				case 0 -> Health.damageOrgan(b, Body.STOMACH, 100, Health.STARVED);
				case 1 -> {
					b.sepsis = 99.999f;
					b.part(BodyPart.LEFT_LEG).infection = 100;
				}
				case 2 -> { for (Part part : b.parts) part.burn = 100; }
				case 3 -> Health.damageOrgan(b, Body.LUNGS, 100, Health.BURNED);
				case 4 -> Health.damageOrgan(b, Body.LUNGS, 100, Health.BREATH);
			}
		}
		new Steps(helper, c).idle(3).then(() -> {
			for (int i = 0; i < p.length; i++) {
				Mannequin m = find(level, p[i]);
				var data = Corpses.data(m);
				c.check(data.cause.equals("bleed"), "cpr: bled out in the same tick as " + injuries[i]);
				data.body.blood += 0.375f;   // a blood bag
				boolean reversible = injuries[i].equals("drowning");
				boolean chance = Corpses.chance(data, 1) > 0;
				boolean revived = Corpses.revive(m) != null;
				c.check(chance == reversible && revived == reversible, "cpr: after transfusion, " + injuries[i]
						+ " should be " + (reversible ? "reversible" : "final") + " (revived " + revived + ")");
				if (!m.isRemoved()) m.discard();
			}
		}).run(() -> leaveOnline(p));
	}

	private static Mannequin find(ServerLevel level, ServerPlayer owner) {
		for (Mannequin m : level.getEntitiesOfClass(Mannequin.class, new AABB(owner.blockPosition()).inflate(6), Corpses::is)) {
			Corpses.Data d = Corpses.data(m);
			if (d != null && d.owner.equals(owner.getUUID())) return m;
		}
		return null;
	}

	private static int count(ServerPlayer p, Item item) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(item)) n += p.getInventory().getItem(i).getCount();
		return n;
	}
}
