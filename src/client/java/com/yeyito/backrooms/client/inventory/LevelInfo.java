package com.yeyito.backrooms.client.inventory;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the Level tab shows for the dimension the player is in. Backrooms levels ({@code backrooms:level_N}) have a
 * number and a name ({@code level.backrooms.level_N}); anywhere else number is -1 and name is the dimension's name.
 */
public record LevelInfo(Identifier dimension, int number, String name, List<Exit> exits) {
	/**
	 * An exit out of this level. status is drawn right-aligned in color (e.g. "340 m NE" in green for one found,
	 * "Rumoured" in orange); at, when known, puts a marker on the map at that column {x, z}.
	 */
	public record Exit(String name, String status, int color, int @Nullable [] at) {}

	private static final Pattern LEVEL = Pattern.compile("level_(\\d+)");

	/** Where the exits list comes from. No other levels exist yet, so nothing is known. */
	public static Function<Identifier, List<Exit>> exitSource = dim -> List.of();

	public boolean isLevel() {
		return number >= 0;
	}

	public static LevelInfo current() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null ? of(Identifier.fromNamespaceAndPath("backrooms", "level_0")) : of(mc.level.dimension().identifier());
	}

	static LevelInfo of(Identifier dim) {
		Matcher m = LEVEL.matcher(dim.getPath());
		if (dim.getNamespace().equals("backrooms") && m.matches()) {
			int n = Integer.parseInt(m.group(1));
			String name = Component.translatableWithFallback("level.backrooms.level_" + n, "").getString();
			return new LevelInfo(dim, n, name, exitSource.apply(dim));
		}
		String name = Component.translatableWithFallback("dimension." + dim.getNamespace() + "." + dim.getPath(), words(dim.getPath())).getString();
		return new LevelInfo(dim, -1, name, exitSource.apply(dim));
	}

	/** "the_nether" -> "The Nether". */
	private static String words(String path) {
		StringBuilder b = new StringBuilder();
		for (String w : path.split("[_/]+")) {
			if (w.isEmpty()) continue;
			if (!b.isEmpty()) b.append(' ');
			b.append(w.substring(0, 1).toUpperCase(Locale.ROOT)).append(w.substring(1));
		}
		return b.toString();
	}
}
