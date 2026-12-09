package com.yeyito.backrooms.health;

/** One body part's state. Mutable; Body serialises it as a flat float list (see FIELDS). */
public final class Part {
	public static final int OK = 0, DISLOCATED = 1, BROKEN = 2, LOST = 3;

	/** Skin and muscle, 0-100. */
	public float skin = 100, muscle = 100;
	/** OK / DISLOCATED / BROKEN / LOST, and how far a dislocation or fracture has healed (0-1). */
	public int bone = OK;
	public float boneHeal;
	/** External bleeding, litres per minute. */
	public float bleed;
	/** 0-100; hidden below 25 (Casualties: Unknown reveals at 25); 100 = the wound turned (rot). */
	public float infection;
	/** Ticks left of disinfection. */
	public int disinfected;
	public float burn, frost;

	/**
	 * Litres a minute a deep burn weeps (plasma: it shows on the hearts like blood, but leaves no drips or trail and
	 * isn't the bleeding moodle). Nothing under 50; 0.06 at 100; a clean dressing halves it. Three parts burnt through
	 * lose ~0.18 L a minute, so a body only burnt in places can still die of it, as the six-part average never could.
	 */
	public float weep() {
		if (lost() || burn <= 50) return 0;
		return (burn - 50) / 50f * 0.06f * (dressed() && !soiled() ? 0.5f : 1);
	}
	public int shards;
	/** Ticks the bite icon stays shown (a bite seeds infection). */
	public int bitten;
	/** Head: ticks of concussion. Torso: internal bleeding, litres per minute. */
	public int concussion;
	public float internal;
	/** Treatments: dressing 0-1 (fades as it soaks through), splint on, tourniquet ticks on (0 = none), stitched. */
	public float dressing;
	public boolean splint, stitched;
	public int tourniquet;
	/** Pain on top of what the injuries give, from new hits and treatments; fades. */
	public float acute;
	/** How far a saw has gone through (0-1); kept if the player stops. */
	public float saw;
	/** Ticks the dressing has been on (0 = none). A dressing stays until taken off; an old one goes bad (soiled). */
	public int dressAge;
	/** How well the splint was put on, 0-1 (straight, along the bone, tied tight). */
	public float splintQ;
	/** A fracture that knit without a splint: weaker for good. */
	public boolean crooked;
	/** A peg leg fitted to this lost leg. */
	public boolean peg;

	public boolean lost() {
		return bone == LOST;
	}

	public boolean dressed() {
		return dressAge > 0;
	}

	/** Soaked through, on too long, or left on a closed wound: it festers instead of helping. */
	public boolean soiled() {
		if (dressAge <= 0) return false;
		boolean closed = bleed == 0 && skin >= 90 && burn < 8;
		return dressing < 0.3f || dressAge > Health.DRESSING_FRESH || closed && dressAge > Health.DRESSING_CLOSED;
	}

	/** Splint left on a knit bone: the limb is stiff until it comes off. */
	public boolean splintStiff() {
		return splint && bone == OK;
	}

	public boolean revealedInfection() {
		return infection >= 25;
	}

	public boolean rotting() {
		return infection >= 100;
	}

	/** Tourniquet left on longer than 9 minutes: the muscle under it dies. */
	public boolean tourniquetOverdue() {
		return tourniquet > Health.TOURNIQUET_SAFE;
	}

	/** Bleeding that actually leaves the body now. */
	public float effectiveBleed() {
		if (tourniquet > 0) return 0;
		float b = stitched ? 0 : bleed * (1 - 0.85f * (dressed() ? dressing : 0));
		return b + shards * 0.01f;
	}

	/** Pain this part gives, 0-100, before drugs. */
	public float pain() {
		if (bone == LOST) return Math.min(100, acute + (bleed > 0 ? 30 : 10));
		float p = acute + (100 - skin) * 0.35f + (100 - muscle) * 0.25f + burn * 0.5f + frost * 0.3f + shards * 12;
		p += switch (bone) {
			case DISLOCATED -> 40;
			case BROKEN -> 60 * (splint ? 0.6f : 1f);
			default -> 0;
		};
		if (tourniquet > 0) p += 25;
		if (crooked) p += 6;
		if (infection >= 25) p += (infection - 25) * 0.3f;
		return Math.max(0, Math.min(100, p));
	}

	/** Worst condition first, for the hotbar shortcut ("treat the worst part"). */
	public float severity() {
		if (bone == LOST) return bleed * 200;
		return effectiveBleed() * 400 + (bone == BROKEN && !splint ? 40 : 0) + (bone == DISLOCATED ? 25 : 0)
				+ shards * 15 + (infection >= 25 && disinfected == 0 ? infection * 0.5f : 0) + (100 - skin) * 0.2f;
	}

	static final int FIELDS = 20;
	/** Fields added after the first save layout, kept in a block after all the parts so old saves still load. */
	static final int EXT = 4;

	void writeExt(float[] a, int o) {
		a[o] = dressAge; a[o + 1] = splintQ; a[o + 2] = crooked ? 1 : 0; a[o + 3] = peg ? 1 : 0;
	}

	void readExt(float[] a, int o) {
		dressAge = (int) a[o]; splintQ = a[o + 1]; crooked = a[o + 2] != 0; peg = a[o + 3] != 0;
	}

	void write(float[] a, int o) {
		a[o] = skin; a[o + 1] = muscle; a[o + 2] = bone; a[o + 3] = boneHeal; a[o + 4] = bleed; a[o + 5] = infection;
		a[o + 6] = disinfected; a[o + 7] = burn; a[o + 8] = frost; a[o + 9] = shards; a[o + 10] = bitten;
		a[o + 11] = concussion; a[o + 12] = internal; a[o + 13] = dressing; a[o + 14] = splint ? 1 : 0;
		a[o + 15] = stitched ? 1 : 0; a[o + 16] = tourniquet; a[o + 17] = acute; a[o + 18] = saw; a[o + 19] = 0;
	}

	void read(float[] a, int o) {
		skin = a[o]; muscle = a[o + 1]; bone = (int) a[o + 2]; boneHeal = a[o + 3]; bleed = a[o + 4]; infection = a[o + 5];
		disinfected = (int) a[o + 6]; burn = a[o + 7]; frost = a[o + 8]; shards = (int) a[o + 9]; bitten = (int) a[o + 10];
		concussion = (int) a[o + 11]; internal = a[o + 12]; dressing = a[o + 13]; splint = a[o + 14] != 0;
		stitched = a[o + 15] != 0; tourniquet = (int) a[o + 16]; acute = a[o + 17]; saw = a[o + 18];
		// saves from before the extension block: a dressing on counts as fresh, a splint as a fair one
		dressAge = dressing > 0.05f ? 1 : 0;
		splintQ = splint ? 0.6f : 0;
	}
}
