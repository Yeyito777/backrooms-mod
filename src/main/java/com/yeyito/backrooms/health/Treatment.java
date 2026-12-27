package com.yeyito.backrooms.health;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.item.BackroomsItems;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Treating a part (HEALTH.md "Treating"). The client runs the minigame and sends what came of it; the server checks
 * the item is really carried, applies the result and uses the item up.
 */
public final class Treatment {
	public static final int WRAP = 0, STITCH = 1, SPLINT = 2, TOURNIQUET = 3, DISINFECT = 4, DRUG = 5, TRANSFUSE = 6,
			SET = 7, PULL = 8, SAW = 9, KIT = 10, UNDRESS = 11, UNSPLINT = 12, NONE = -1;
	/** Chest compressions and breaths on a body whose heart has stopped (Care.md): bare hands, others only. */
	public static final int CPR = 14;

	/** Bare-handed actions: no item is used. */
	public static boolean bare(int action) {
		return action == SET || action == PULL || action == UNDRESS || action == UNSPLINT || action == CPR;
	}
	/** A peg leg onto a lost leg (sent again with one fitted: take it off; the peg is the item, so not bare). */
	public static final int FIT = 13;

	/**
	 * part, action, item (minecraft:air for bare hands), amount (progress or quality, 0-1), count (hits, shards out),
	 * For FIT and TOURNIQUET, count is 1 to apply, -1 to remove, 0 for the old client toggle.
	 * target: the entity id of the one being treated (another player or a body), or -1 for yourself.
	 */
	public record Treat(int part, int action, Identifier item, float amount, int count, int target) implements CustomPacketPayload {
		public static final Type<Treat> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "treat"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Treat> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Treat::part, ByteBufCodecs.VAR_INT, Treat::action, Identifier.STREAM_CODEC, Treat::item,
				ByteBufCodecs.FLOAT, Treat::amount, ByteBufCodecs.VAR_INT, Treat::count, ByteBufCodecs.VAR_INT, Treat::target, Treat::new);

		public Treat(int part, int action, Identifier item, float amount, int count) {
			this(part, action, item, amount, count, -1);
		}

		@Override
		public Type<Treat> type() {
			return TYPE;
		}
	}

	private Treatment() {}

	static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Treat.TYPE, Treat.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Treat.TYPE, (t, ctx) -> receive(ctx.player(), t));
	}

	// ---------- what each item does (shared with the client's card) ----------
	public static int action(ItemStack stack) {
		if (stack.isEmpty()) return NONE;
		Item i = stack.getItem();
		if (i == BackroomsItems.BANDAGE || i == BackroomsItems.CLOTH_SCRAP || i == BackroomsItems.DUCT_TAPE) return WRAP;
		if (i == BackroomsItems.SUTURE_KIT) return STITCH;
		if (i == BackroomsItems.SPLINT) return SPLINT;
		if (i == BackroomsItems.TOURNIQUET) return TOURNIQUET;
		if (i == BackroomsItems.ANTISEPTIC) return DISINFECT;
		if (i == BackroomsItems.PAINKILLERS || i == BackroomsItems.SEDATIVES || i == BackroomsItems.ADRENALINE) return DRUG;
		if (i == BackroomsItems.BLOOD_BAG) return TRANSFUSE;
		if (i == BackroomsItems.TWEEZERS) return PULL;
		if (i == BackroomsItems.FIRST_AID_KIT) return KIT;
		if (i == BackroomsItems.PEG_LEG) return FIT;
		if (stack.is(AMPUTATES)) return SAW;
		return NONE;
	}

	/** What can cut a limb off (#backrooms:amputates): swords, axes, the box cutter. */
	public static final net.minecraft.tags.TagKey<Item> AMPUTATES = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
			Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "amputates"));

	/** How fast a tool saws, per stroke: a blade made for boxes takes about three times as long. */
	public static float sawSpeed(ItemStack stack) {
		return stack.is(BackroomsItems.BOX_CUTTER) ? 0.35f : 1;
	}

	/** Acts on the whole body, not a chosen part. */
	public static boolean bodyWide(int action) {
		return action == DRUG || action == TRANSFUSE;
	}

	/** Why this can't be done to this part of your own body right now, or null if it can (and would help). */
	public static String refusal(Body b, BodyPart part, int action, ItemStack stack) {
		return refusal(b, part, action, stack, Patient.SELF, b.pain());
	}

	/**
	 * Why this can't be done to this part right now, or null if it can. {@code who}: yourself, someone awake, someone
	 * out cold (passed out or asleep) or a body; {@code handsPain}: the pain of whoever does it (above 75 they can't set
	 * a joint or pull a shard by hand).
	 */
	public static String refusal(Body b, BodyPart part, int action, ItemStack stack, Patient who, float handsPain) {
		Part t = b.part(part);
		if (who == Patient.BODY) {
			switch (action) {
				case CPR -> {
					return null;
				}
				case DRUG -> {
					if (!stack.is(BackroomsItems.ADRENALINE)) return "They're past that.";
				}
				case SET, PULL, UNSPLINT, FIT, KIT, DISINFECT, SAW -> {
					return "It won't help them now.";
				}
				default -> {}
			}
		} else if (action == CPR) return who == Patient.SELF ? "Not on yourself." : "Their heart is beating.";
		if (who == Patient.OUT && action == DRUG && !stack.is(BackroomsItems.ADRENALINE)) return "They can't swallow.";
		return switch (action) {
			case WRAP -> t.soiled() ? "Take the old dressing off first." : t.dressed() && t.dressing >= 0.95f ? "Already dressed." : t.skin >= 95 && t.bleed == 0 && !t.lost() && t.bone != Part.BROKEN ? "Nothing to dress." : null;
			case STITCH -> t.stitched ? "Already stitched." : t.bleed <= 0 && t.skin >= 60 ? "No open cut." : null;
			case SPLINT -> !part.limb() ? "Only arms and legs." : t.lost() ? "Nothing left to splint." : t.splint ? "Already splinted."
					: t.bone == Part.OK ? "The bone is fine." : null;
			case UNDRESS -> t.dressed() ? null : "No dressing on.";
			case UNSPLINT -> !t.splint ? "No splint on." : t.bone != Part.OK ? "It hasn't knit yet." : null;
			case TOURNIQUET -> !part.limb() ? "Only arms and legs." : t.tourniquet == 0 && t.bleed <= 0 ? "Not bleeding." : null;
			case DISINFECT -> t.disinfected > 600 ? "Already clean." : t.lost() && t.bleed == 0 && t.skin >= 60 ? "Nothing to clean." : null;
			case PULL -> t.shards == 0 ? "No shard." : !stack.is(BackroomsItems.TWEEZERS) && handsPain > 75 ? "Too much pain to do it by hand." : null;
			case SET -> t.bone != Part.DISLOCATED ? "Nothing to set." : handsPain > 75 ? "Too much pain to do it by hand." : null;
			case SAW -> !part.limb() ? "Only arms and legs." : t.lost() ? "Already gone." : null;
			case KIT -> kitHelps(t, part) ? null : "Nothing to treat.";
			case FIT -> !part.leg() || !t.lost() ? "Only on a lost leg." : t.peg ? "Already fitted." : t.bleed > 0.02f ? "Let the stump close first." : null;
			case DRUG -> null;
			case TRANSFUSE -> b.blood + b.transfusing >= Body.BLOOD_FULL ? "Full of blood." : null;
			default -> "That doesn't help.";
		};
	}

	private static boolean kitHelps(Part t, BodyPart part) {
		return t.bleed > 0 || t.skin < 80 || t.infection > 0 || t.bone != Part.OK && part.limb() && !t.lost() && !t.splint;
	}

	// ---------- the server ----------
	/** A drug or blood bag used straight from the hand. */
	static void useBodyWide(ServerPlayer p, ItemStack stack) {
		receive(p, new Treat(BodyPart.TORSO.ordinal(), action(stack), BuiltInRegistries.ITEM.getKey(stack.getItem()), 1, 0), stack);
	}

	/** Apply a treatment as if {@code p} had sent it (tests use this directly). */
	public static void receive(ServerPlayer p, Treat t) {
		receive(p, t, null);
	}

	private static void receive(ServerPlayer p, Treat t, ItemStack held) {
		if (!Health.active(p)) return;
		Body own = Health.body(p);
		if (own.unconscious || com.yeyito.backrooms.sleep.Sleep.asleep(p)) return;
		// whose body: your own, another player's in reach, or a body's
		Entity at = p;
		Patient who = Patient.SELF;
		Body b = own;
		if (t.target() >= 0 && t.target() != p.getId()) {
			Entity e = p.level().getEntity(t.target());
			if (e == null || !Care.inReach(p, e)) return;
			if (e instanceof ServerPlayer other && Health.active(other)) {
				b = Health.body(other);
				who = Care.down(other) ? Patient.OUT : Patient.AWAKE;
			} else if (Corpses.is(e)) {
				b = Corpses.body(e);
				who = Patient.BODY;
			} else return;
			at = e;
		}
		BodyPart part = BodyPart.of(t.part());
		int action = t.action();
		Part x = b.part(part);
		boolean untie = action == TOURNIQUET && x.tourniquet > 0;
		boolean unfit = action == FIT && x.peg;
		// Another pair of hands can finish first. A stale application must not take theirs off (or vice versa).
		if ((action == TOURNIQUET || action == FIT) && t.count() != 0 && (t.count() < 0) != (untie || unfit)) return;
		Item item = BuiltInRegistries.ITEM.getValue(t.item());
		ItemStack stack = held != null ? held : item == Items.AIR ? ItemStack.EMPTY : find(p, item);
		if (untie && stack.isEmpty()) stack = new ItemStack(BackroomsItems.TOURNIQUET);   // taking one off needs none in the bag
		if (unfit && stack.isEmpty()) stack = new ItemStack(BackroomsItems.PEG_LEG);
		if (item != Items.AIR && stack.isEmpty()) return;
		boolean bare = stack.isEmpty();
		if (bare ? !bare(action) : action(stack) != action) return;
		if (refusal(b, part, action, stack, who, own.pain()) != null && action != TOURNIQUET && !unfit) return;
		if (action == CPR) {
			Corpses.cpr(p, at, t.amount(), t.count());
			return;
		}
		float acuteBefore = b.part(part).acute;
		float amount = Math.max(0, Math.min(1, t.amount()));
		boolean use = true;
		switch (action) {
			case WRAP -> {
				if (amount < 0.1f) return;
				float quality = item == BackroomsItems.BANDAGE ? 1 : item == BackroomsItems.CLOTH_SCRAP ? 0.7f : 0.5f;
				x.dressing = Math.max(x.dressing, quality * amount);
				x.dressAge = 1;
				if (!x.lost()) x.skin = Math.min(100, x.skin + 4 * amount);
				if (item == BackroomsItems.CLOTH_SCRAP && x.disinfected == 0 && x.skin < 60) x.infection = Math.min(100, x.infection + 6);
				sound(at, SoundEvents.WOOL_PLACE);
			}
			case STITCH -> {
				if (amount <= 0) return;
				x.bleed *= 1 - amount;
				x.acute += 6 + 24 * amount;
				if (amount >= 0.99f) {
					x.stitched = true;
					x.bleed = 0;
				}
				sound(at, SoundEvents.ARMOR_EQUIP_LEATHER.value());
			}
			case UNDRESS -> {
				use = false;
				// an old dressing sticks to a raw wound
				if (x.skin < 60) x.acute += x.soiled() ? 14 : 8;
				x.dressing = 0;
				x.dressAge = 0;
				at.level().playSound(null, at.getX(), at.getY(), at.getZ(), BodySounds.UNROLL, SoundSource.PLAYERS, 0.6f, 0.75f);
			}
			case UNSPLINT -> {
				use = false;
				x.splint = false;
				x.splintQ = 0;
				p.getInventory().placeItemBackInInventory(new ItemStack(BackroomsItems.SPLINT), net.minecraft.util.Prediction.SERVER_ONLY);
				sound(at, SoundEvents.WOOD_HIT);
			}
			case SPLINT -> {
				if (amount < 0.05f) return;
				x.splint = true;
				// amount: how well it went on (straightened, laid along the bone, tied tight)
				x.splintQ = Math.max(0.15f, amount);
				x.acute += x.bone == Part.BROKEN ? 25 : 10;
				sound(at, SoundEvents.WOOD_PLACE);
			}
			case TOURNIQUET -> {
				if (x.tourniquet > 0) {
					x.tourniquet = 0;
					use = false;
					p.getInventory().placeItemBackInInventory(new ItemStack(BackroomsItems.TOURNIQUET), net.minecraft.util.Prediction.SERVER_ONLY);
				} else {
					if (!part.limb() || x.bleed <= 0 && !x.lost()) return;
					x.tourniquet = 1;
					x.acute += 15;
				}
				sound(at, SoundEvents.ARMOR_EQUIP_LEATHER.value());
			}
			case DISINFECT -> {
				x.disinfected = 6000;
				x.acute += 20;
				sound(at, SoundEvents.BOTTLE_EMPTY);
			}
			case DRUG -> {
				if (item == BackroomsItems.PAINKILLERS) b.painkillers = 6000;
				else if (item == BackroomsItems.SEDATIVES) {
					b.sedatives = 4800;
					b.conscious = Math.max(0.05f, b.conscious - 0.15f);
				} else {
					b.adrenaline = 1800;
					b.crash = 0;
					b.conscious = Math.max(b.conscious, 0.85f);
				}
				sound(at, SoundEvents.GENERIC_DRINK.value());
			}
			case TRANSFUSE -> {
				if (b.blood + b.transfusing >= Body.BLOOD_FULL) return;
				b.transfusing += 0.375f;
				sound(at, SoundEvents.BOTTLE_EMPTY);
			}
			case KIT -> {
				x.disinfected = Math.max(x.disinfected, 6000);
				x.dressing = 1;
				x.dressAge = 1;
				x.bleed *= 0.5f;
				if (part.limb() && !x.lost() && x.bone != Part.OK && !x.splint) {
					x.splint = true;
					x.splintQ = 0.8f;
				}
				x.acute += 10;
				sound(at, SoundEvents.WOOL_PLACE);
			}
			case SET -> {
				int hits = Math.min(12, Math.max(0, t.count()));
				use = false;
				for (int i = 0; i < hits; i++) {
					x.acute += 12;
					if (p.getRandom().nextFloat() < 0.05f) {
						x.bone = Part.BROKEN;
						x.boneHeal = 0;
						sound(at, SoundEvents.SKELETON_HURT);
						break;
					}
				}
				if (x.bone == Part.DISLOCATED && amount >= 1) {
					x.bone = Part.OK;
					x.boneHeal = 0;
					sound(at, SoundEvents.BONE_BLOCK_PLACE);
				}
			}
			case PULL -> {
				boolean tweezers = item == BackroomsItems.TWEEZERS;
				float tear = tweezers ? 0 : amount;
				x.skin = Math.max(0, x.skin - 25 * tear);
				x.bleed += 0.04f * tear;
				x.acute += 8 + 30 * tear;
				if (t.count() > 0) x.shards = Math.max(0, x.shards - 1);
				use = tweezers && t.count() > 0;
			}
			case FIT -> {
				use = !unfit;
				x.peg = !unfit;
				x.acute = Math.min(100, x.acute + (unfit ? 4 : 10));
				if (unfit) p.getInventory().placeItemBackInInventory(new ItemStack(BackroomsItems.PEG_LEG), net.minecraft.util.Prediction.SERVER_ONLY);
				sound(at, unfit ? SoundEvents.WOOD_BREAK : SoundEvents.WOOD_PLACE);
			}
			case SAW -> {
				// The last stroke can report a full completion even after previous strokes were applied.
				amount = Math.min(amount, 1 - x.saw);
				if (amount <= 0) return;
				x.saw += amount;
				x.acute = 100;
				x.bleed += 0.25f * amount;
				use = false;
				stack.hurtAndBreak(Math.max(1, Math.round(amount * 12)), p.level(), p, broken -> {});
				if (x.saw >= 1) amputate(b, part);
				sound(at, x.lost() ? SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH : SoundEvents.PLAYER_HURT);
			}
			default -> {
				return;
			}
		}
		if (use) consume(p, stack);
		if (at instanceof ServerPlayer patient) {
			Health.markDirty(patient);
			if (who.other()) Care.treated(p, patient, part, action, b.part(part).acute - acuteBefore);
		} else if (who == Patient.BODY) {
			if (action == TRANSFUSE) {   // no heart to draw it in slowly: it goes straight in
				b.blood += b.transfusing;
				b.transfusing = 0;
			}
			Corpses.changed(at);
		}
	}

	/** The limb is gone: the stump bleeds hard and hurts; whatever was wrong with the limb goes with it. */
	static void amputate(Body b, BodyPart part) {
		Part x = b.part(part);
		x.bone = Part.LOST;
		x.skin = 0;
		x.muscle = 0;
		x.boneHeal = 0;
		x.infection = 0;
		x.burn = 0;
		x.frost = 0;
		x.shards = 0;
		x.bitten = 0;
		x.dressing = 0;
		x.dressAge = 0;
		x.splint = false;
		x.splintQ = 0;
		x.crooked = false;
		x.stitched = false;
		x.disinfected = 0;
		x.saw = 0;
		x.bleed = Math.max(x.tourniquet > 0 ? 0.1f : 0.35f, x.bleed);
		x.acute = 100;
		Part torso = b.part(BodyPart.TORSO);
		torso.muscle = Math.max(0, torso.muscle - 15);
		torso.acute = Math.min(100, torso.acute + 40);
	}

	private static ItemStack find(ServerPlayer p, Item item) {
		ItemStack carried = p.containerMenu.getCarried();
		if (carried.is(item)) return carried;
		if (p.getMainHandItem().is(item)) return p.getMainHandItem();
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			ItemStack s = p.getInventory().getItem(i);
			if (s.is(item)) return s;
		}
		return ItemStack.EMPTY;
	}

	private static void consume(ServerPlayer p, ItemStack stack) {
		if (stack.isEmpty() || p.hasInfiniteMaterials()) return;
		if (stack.isDamageableItem()) {
			stack.setDamageValue(stack.getDamageValue() + 1);
			if (stack.getDamageValue() >= stack.getMaxDamage()) stack.shrink(1);
		} else stack.shrink(1);
		p.containerMenu.broadcastChanges();
	}

	private static void sound(Entity at, net.minecraft.sounds.SoundEvent s) {
		at.level().playSound(null, at.getX(), at.getY(), at.getZ(), s, SoundSource.PLAYERS, 0.6f, 1);
	}
}
