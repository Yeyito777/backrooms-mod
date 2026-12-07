package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.ColumnMenu;
import com.yeyito.backrooms.client.menu.MenuHost;
import com.yeyito.backrooms.client.menu.StyledCreateWorld;
import com.yeyito.backrooms.client.menu.StyledMenuScreen;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.CreateBuffetWorldScreen;
import net.minecraft.client.gui.screens.CreateFlatWorldScreen;
import net.minecraft.client.gui.screens.PresetFlatWorldScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.InWorldGameRulesScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.worldselection.AbstractGameRulesScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.ExperimentsScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationGameRulesScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Lane world-setup: Create World's sub-screens (Game Rules, Data Packs, Experiments, Superflat + presets, Single
 * Biome), Resource Packs and the in-world Game Rules, each restyled as a text column, driven by the real mouse and
 * keyboard. Screenshots: setup-*.png.
 */
final class WorldSetupQa {
	private WorldSetupQa() {}

	private static final Function<Minecraft, ColumnMenu> HOST = mc -> mc.gui.screen() instanceof StyledMenuScreen s && s.backrooms$host() != null
			? s.backrooms$host().menu : null;
	private static final Function<Minecraft, ColumnMenu> CREATE = mc -> ((StyledCreateWorld) mc.gui.screen()).backrooms$createMenu();
	private static final Function<Minecraft, ColumnMenu> TITLE = mc -> ((BackroomsTitleScreen) mc.gui.screen()).menu();

	// ---------- helpers ----------
	private static void check(boolean ok, String what) {
		ClickQa.check(ok, "world-setup: " + what);
	}

	private static void section(String name, Runnable body) {
		try {
			body.run();
		} catch (Throwable t) {
			t.printStackTrace();
			check(false, name + " threw " + t);
			// back to Create World (or the title) so the next section starts clean
			for (int k = 0; k < 4; k++) {
				ClientGameTestContext c = CTX;
				if (c == null) break;
				if (c.computeOnClient(m -> m.gui.screen() instanceof CreateWorldScreen || m.gui.screen() instanceof BackroomsTitleScreen || m.gui.screen() == null)) break;
				c.runOnClient(m -> m.gui.screen().onClose());
				c.waitTicks(3);
			}
		}
	}

	private static @org.jspecify.annotations.Nullable ClientGameTestContext CTX;

	private static double[] centre(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		return ctx.computeOnClient(mc -> {
			int[] b = menu.apply(mc).itemBox(mc.font, c, i);
			double s = mc.getWindow().getGuiScale();
			return new double[]{(b[0] + Math.min(b[2], 60) / 2.0) * s, (b[1] + b[3] / 2.0) * s};
		});
	}

	private static void hover(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		double[] p = centre(ctx, menu, c, i);
		ctx.getInput().setCursorPos(p[0], p[1]);
		ctx.waitTicks(2);
	}

	private static void click(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, int i) {
		hover(ctx, menu, c, i);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	private static void clickAt(ClientGameTestContext ctx, double gx, double gy) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gx * s, gy * s);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	/** The row of column c whose label satisfies test, or -1. */
	private static int find(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, Predicate<String> test) {
		return ctx.computeOnClient(mc -> {
			ColumnMenu m = menu.apply(mc);
			for (int i = 0; i < m.size(c); i++) if (test.test(m.label(c, i))) return i;
			return -1;
		});
	}

	private static int find(ClientGameTestContext ctx, Function<Minecraft, ColumnMenu> menu, int c, String label) {
		return find(ctx, menu, c, label::equals);
	}

	private static String category(ClientGameTestContext ctx, GameRuleCategory c) {
		return ctx.computeOnClient(mc -> c.label().getString());
	}

	private static String key(String k) {
		return Component.translatable(k).getString();
	}

	private static void key(ClientGameTestContext ctx, int key) {
		ctx.getInput().pressKey(key);
		ctx.waitTicks(2);
	}

	private static void away(ClientGameTestContext ctx) {
		ctx.getInput().setCursorPos(1900, 1060);
		ctx.waitTicks(2);
	}

	private static boolean styled(Minecraft mc) {
		return HOST.apply(mc) != null;
	}

	private static Object field(Object o, String name) {
		try {
			for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
				try {
					Field f = c.getDeclaredField(name);
					f.setAccessible(true);
					return f.get(o);
				} catch (NoSuchFieldException e) {
					// up
				}
			}
			throw new IllegalStateException("no field " + name);
		} catch (IllegalAccessException e) {
			throw new RuntimeException(e);
		}
	}

	private static GameRules rules(Minecraft mc) {
		return (GameRules) field(mc.gui.screen(), "gameRules");
	}

	private static WorldCreationUiState ui(Minecraft mc) {
		return ((CreateWorldScreen) mc.gui.screen()).getUiState();
	}

	private static void guiScale4(ClientGameTestContext ctx, String shot) {
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(4);
			mc.resizeGui();
		});
		ctx.waitTicks(3);
		int[] fit = ctx.computeOnClient(mc -> {
			ColumnMenu m = HOST.apply(mc);
			int c = m.depth() - 1, right = 0;
			for (int i = 0; i < m.size(c); i++) {
				int[] b = m.itemBox(mc.font, c, i);
				right = Math.max(right, b[0] + b[2]);
			}
			return new int[]{right, mc.gui.screen().width};
		});
		check(fit[0] <= fit[1], shot + ": at GUI scale 4 the deepest column stays on screen " + java.util.Arrays.toString(fit));
		Qa.shot(ctx, shot);
		Qa.mockupWindow(ctx);
		ctx.waitTicks(2);
	}

	// ---------- Create World ----------
	static void run(ClientGameTestContext ctx) {
		CTX = ctx;
		section("create", () -> {
			Qa.mockupWindow(ctx);
			ctx.setScreen(BackroomsTitleScreen::new);
			ctx.waitTicks(3);
			click(ctx, TITLE, 0, 0);
			ctx.waitFor(mc -> TITLE.apply(mc).depth() == 2 && TITLE.apply(mc).size(1) >= 2, 200);
			int newWorld = ctx.computeOnClient(mc -> TITLE.apply(mc).size(1) - 2);
			click(ctx, TITLE, 1, newWorld);
			ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 600);
			ctx.waitTicks(5);
		});
		section("game rules", () -> gameRules(ctx));
		section("data packs", () -> dataPacks(ctx));
		section("experiments", () -> experiments(ctx));
		section("superflat", () -> superflat(ctx));
		section("single biome", () -> singleBiome(ctx));
		section("resource packs", () -> resourcePacks(ctx));
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.waitTicks(3);
	}

	private static void openMore(ClientGameTestContext ctx, String item) {
		if (ctx.computeOnClient(mc -> CREATE.apply(mc).depth() != 2 || !CREATE.apply(mc).label(1, 0).equals(key("selectWorld.gameRules")))) {
			ctx.runOnClient(mc -> CREATE.apply(mc).closeAll());
			click(ctx, CREATE, 0, 5);
		}
		click(ctx, CREATE, 1, find(ctx, CREATE, 1, key(item)));
	}

	private static void gameRules(ClientGameTestContext ctx) {
		openMore(ctx, "selectWorld.gameRules");
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof WorldCreationGameRulesScreen && styled(mc)), "More > Game Rules opens the restyled game rules");
		away(ctx);
		Qa.shot(ctx, "setup-1-gamerules");
		// typing searches at once (the search row starts out typing, like vanilla's focused box)
		ctx.getInput().typeChars("keep");
		ctx.waitTicks(3);
		String keepInv = key("gamerule.minecraft.keep_inventory");
		int row = find(ctx, HOST, 1, keepInv);
		check(ctx.computeOnClient(mc -> HOST.apply(mc).depth()) == 2 && row >= 0, "typing 'keep' opens the results with Keep Inventory");
		Qa.shot(ctx, "setup-2-gamerules-search");
		boolean before = ctx.computeOnClient(mc -> rules(mc).get(GameRules.KEEP_INVENTORY));
		click(ctx, HOST, 1, row);
		check(ctx.computeOnClient(mc -> rules(mc).get(GameRules.KEEP_INVENTORY)) != before, "clicking Keep Inventory in the results toggles it");

		// categories by mouse; a number typed in place
		int updates = find(ctx, HOST, 0, category(ctx, GameRuleCategory.UPDATES));
		click(ctx, HOST, 0, updates);
		check(ctx.computeOnClient(mc -> HOST.apply(mc).depth()) == 2 && find(ctx, HOST, 1, key("gamerule.minecraft.random_tick_speed")) >= 0,
				"clicking World Updates opens its rules (closing the results)");
		int tick = find(ctx, HOST, 1, key("gamerule.minecraft.random_tick_speed"));
		hover(ctx, HOST, 1, tick);
		Qa.shot(ctx, "setup-3-gamerules-category");
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
		ctx.getInput().typeChars("7");
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> rules(mc).get(GameRules.RANDOM_TICK_SPEED)) == 7, "clicking Random Tick Speed and typing 7 sets it");
		ctx.getInput().typeChars("x");
		ctx.waitTicks(2);
		int done = ctx.computeOnClient(mc -> HOST.apply(mc).size(0) - 2);
		Qa.shot(ctx, "setup-4-gamerules-invalid");
		click(ctx, HOST, 0, done);
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof WorldCreationGameRulesScreen), "Done does nothing while a number is invalid");
		click(ctx, HOST, 0, updates);
		click(ctx, HOST, 1, tick);
		key(ctx, InputConstants.KEY_BACKSPACE);
		ctx.getInput().typeChars("7");
		ctx.waitTicks(2);
		key(ctx, InputConstants.KEY_RETURN);

		// keyboard: Down moves through the longest category's rules, scrolling the column
		int longest = ctx.computeOnClient(mc -> {
			ColumnMenu m = HOST.apply(mc);
			int best = -1, most = 0;
			for (int i = 1; i < m.size(0) - 2; i++) {
				m.closeAll();
				m.activate(m.rootItem(i));
				if (m.size(1) > most) {
					most = m.size(1);
					best = i;
				}
			}
			m.closeAll();
			return best;
		});
		click(ctx, HOST, 0, longest);
		int before0 = ctx.computeOnClient(mc -> HOST.apply(mc).itemBox(mc.font, 1, 0)[1]);
		int downs = ctx.computeOnClient(mc -> HOST.apply(mc).size(1) - 1 - HOST.apply(mc).hover());
		for (int k = 0; k < downs; k++) ctx.getInput().pressKey(InputConstants.KEY_DOWN);
		ctx.waitTicks(2);
		int after0 = ctx.computeOnClient(mc -> HOST.apply(mc).itemBox(mc.font, 1, 0)[1]);
		check(after0 < before0, "Down through a long rule column scrolls it (first row y " + before0 + " -> " + after0 + ")");
		Qa.shot(ctx, "setup-5-gamerules-keyboard");
		// the mouse wheel scrolls it back over the column
		hover(ctx, HOST, 1, ctx.computeOnClient(mc -> HOST.apply(mc).hover()));
		ctx.getInput().scroll(20);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> HOST.apply(mc).itemBox(mc.font, 1, 0)[1]) == before0, "the mouse wheel scrolls the rules back to the top");
		guiScale4(ctx, "setup-6-gamerules-guiscale4");

		// Escape closes the rules column; Done applies to Create World
		key(ctx, InputConstants.KEY_ESCAPE);
		check(ctx.computeOnClient(mc -> HOST.apply(mc).depth()) == 1, "Escape closes the open column");
		click(ctx, HOST, 0, ctx.computeOnClient(mc -> HOST.apply(mc).size(0) - 2));
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreateWorldScreen && ui(mc).getGameRules().get(GameRules.RANDOM_TICK_SPEED) == 7
				&& ui(mc).getGameRules().get(GameRules.KEEP_INVENTORY) != before), "Done applies the rules to the new world");

		// Cancel discards
		openMore(ctx, "selectWorld.gameRules");
		int player = find(ctx, HOST, 0, category(ctx, GameRuleCategory.PLAYER));
		click(ctx, HOST, 0, player);
		int keep = find(ctx, HOST, 1, keepInv);
		click(ctx, HOST, 1, keep);
		click(ctx, HOST, 0, ctx.computeOnClient(mc -> HOST.apply(mc).size(0) - 1));
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreateWorldScreen && ui(mc).getGameRules().get(GameRules.KEEP_INVENTORY) != before),
				"Cancel leaves the rules as they were");
	}

	private static List<String> packs(Minecraft mc, boolean selected) {
		PackSelectionModel model = (PackSelectionModel) field(mc.gui.screen(), "model");
		return new ArrayList<>((selected ? model.getSelected() : model.getUnselected()).map(PackSelectionModel.Entry::getId).toList());
	}

	private static void dataPacks(ClientGameTestContext ctx) {
		openMore(ctx, "selectWorld.dataPacks");
		ctx.waitFor(mc -> mc.gui.screen() instanceof PackSelectionScreen && styled(mc), 600);
		check(true, "More > Data Packs opens the restyled pack list");
		System.out.println("[world-setup] data packs selected " + ctx.computeOnClient(mc -> packs(mc, true)) + " available " + ctx.computeOnClient(mc -> packs(mc, false)));
		away(ctx);
		Qa.shot(ctx, "setup-7-datapacks");
		int avail = find(ctx, HOST, 0, key("pack.available.title"));
		int first = avail + 1;
		String id = ctx.computeOnClient(mc -> packs(mc, false).isEmpty() ? null : packs(mc, false).getFirst());
		if (id != null && ctx.computeOnClient(mc -> HOST.apply(mc).size(0)) > first + 2) {
			click(ctx, HOST, 0, first);
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> packs(mc, true).contains(id)), "clicking an available data pack selects it (" + id + ")");
			Qa.shot(ctx, "setup-8-datapacks-selected");
			int row = ctx.computeOnClient(mc -> 1 + packs(mc, true).indexOf(id));
			click(ctx, HOST, 0, row);
			ctx.waitTicks(3);
			check(ctx.computeOnClient(mc -> !packs(mc, true).contains(id)), "clicking it again puts it back (" + id + ")");
		} else {
			check(false, "no available data pack to try");
		}
		click(ctx, HOST, 0, ctx.computeOnClient(mc -> HOST.apply(mc).size(0) - 1));
		ctx.waitFor(mc -> mc.gui.screen() instanceof CreateWorldScreen, 1200);
		check(true, "Done returns to Create World");
	}

	private static void experiments(ClientGameTestContext ctx) {
		openMore(ctx, "selectWorld.experiments");
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof ExperimentsScreen && styled(mc)), "More > Experiments opens the restyled experiments");
		hover(ctx, HOST, 0, 0);
		Qa.shot(ctx, "setup-9-experiments");
		@SuppressWarnings("unchecked")
		Function<Minecraft, Boolean> firstOn = mc -> ((it.unimi.dsi.fastutil.objects.Object2BooleanMap<Object>) field(mc.gui.screen(), "packs")).values().iterator().nextBoolean();
		boolean on = ctx.computeOnClient(firstOn::apply);
		click(ctx, HOST, 0, 0);
		check(ctx.computeOnClient(firstOn::apply) != on, "clicking an experiment toggles it");
		key(ctx, InputConstants.KEY_RETURN);
		check(ctx.computeOnClient(firstOn::apply) == on, "Enter toggles it back");
		key(ctx, InputConstants.KEY_ESCAPE);
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreateWorldScreen), "Escape cancels back to Create World");
	}

	private static Optional<ResourceKey<WorldPreset>> preset(Minecraft mc) {
		return ui(mc).getWorldType().preset() == null ? Optional.empty() : ui(mc).getWorldType().preset().unwrapKey();
	}

	private static void worldType(ClientGameTestContext ctx, ResourceKey<WorldPreset> want) {
		ctx.runOnClient(mc -> CREATE.apply(mc).closeAll());
		click(ctx, CREATE, 0, 4);
		for (int k = 0; k < 12 && !ctx.computeOnClient(mc -> preset(mc).equals(Optional.of(want))); k++) click(ctx, CREATE, 1, 1);
		check(ctx.computeOnClient(mc -> preset(mc).equals(Optional.of(want))), "clicking World Type reaches " + want.identifier());
		click(ctx, CREATE, 1, 2);
	}

	private static int layers(Minecraft mc) {
		return ((CreateFlatWorldScreen) mc.gui.screen()).settings().getLayersInfo().size();
	}

	private static void superflat(ClientGameTestContext ctx) {
		worldType(ctx, WorldPresets.FLAT);
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreateFlatWorldScreen && styled(mc)), "Customize on Superflat opens the restyled layers");
		away(ctx);
		Qa.shot(ctx, "setup-10-superflat");
		int n = ctx.computeOnClient(WorldSetupQa::layers);
		click(ctx, HOST, 0, 0);
		check(ctx.computeOnClient(mc -> HOST.apply(mc).depth()) == 2, "clicking a layer opens its column");
		hover(ctx, HOST, 1, 0);
		Qa.shot(ctx, "setup-11-superflat-layer");
		click(ctx, HOST, 1, 0);
		check(ctx.computeOnClient(WorldSetupQa::layers) == n - 1 && ctx.computeOnClient(mc -> HOST.apply(mc).depth()) == 1,
				"Remove Layer removes the top layer (" + n + " -> " + ctx.computeOnClient(WorldSetupQa::layers) + ")");
		click(ctx, HOST, 0, find(ctx, HOST, 0, key("createWorld.customize.presets")));
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof PresetFlatWorldScreen && styled(mc)), "Presets opens the restyled presets");
		away(ctx);
		Qa.shot(ctx, "setup-12-presets");
		int tunnel = find(ctx, HOST, 0, key("flat_world_preset.minecraft.tunnelers_dream"));
		check(tunnel > 0, "the presets list Tunnelers' Dream");
		click(ctx, HOST, 0, tunnel);
		int got = ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreateFlatWorldScreen ? layers(mc) : -1);
		check(got == 4, "clicking Tunnelers' Dream applies it (bedrock, stone, dirt, grass: 4 layers, got " + got + ")");
		Qa.shot(ctx, "setup-13-superflat-tunnelers");
		// a typed code: one row of Use Preset
		click(ctx, HOST, 0, find(ctx, HOST, 0, key("createWorld.customize.presets")));
		click(ctx, HOST, 0, 0);
		ctx.getInput().typeChars("minecraft:bedrock,3*minecraft:stone;minecraft:plains");
		ctx.waitTicks(2);
		key(ctx, InputConstants.KEY_RETURN);
		click(ctx, HOST, 0, find(ctx, HOST, 0, key("createWorld.customize.presets.select")));
		got = ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreateFlatWorldScreen ? layers(mc) : -1);
		check(got == 2, "typing a preset code and Use Preset applies it (2 layers, got " + got + ")");
		click(ctx, HOST, 0, find(ctx, HOST, 0, key("gui.done")));
		check(ctx.computeOnClient(mc -> {
			if (!(mc.gui.screen() instanceof CreateWorldScreen)) return false;
			ChunkGenerator gen = ui(mc).getSettings().selectedDimensions().overworld();
			return gen instanceof FlatLevelSource flat && flat.settings().getLayersInfo().size() == 2;
		}), "Done gives the new world those layers");
	}

	private static void singleBiome(ClientGameTestContext ctx) {
		worldType(ctx, WorldPresets.SINGLE_BIOME_SURFACE);
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreateBuffetWorldScreen && styled(mc)), "Customize on Single Biome opens the restyled biome picker");
		away(ctx);
		Qa.shot(ctx, "setup-14-biome");
		click(ctx, HOST, 0, 0);
		check(ctx.computeOnClient(mc -> HOST.apply(mc).depth()) == 2 && ctx.computeOnClient(mc -> HOST.apply(mc).size(1)) > 40,
				"clicking Biome opens every biome");
		ctx.getInput().typeChars("des");
		ctx.waitTicks(3);
		int desert = find(ctx, HOST, 1, key("biome.minecraft.desert"));
		check(desert > 0 && ctx.computeOnClient(mc -> HOST.apply(mc).size(1)) < 6, "typing 'des' filters the biomes to Desert");
		hover(ctx, HOST, 1, desert);
		Qa.shot(ctx, "setup-15-biome-search");
		click(ctx, HOST, 1, desert);
		check(ctx.computeOnClient(mc -> HOST.apply(mc).depth()) == 1, "clicking Desert picks it and closes the list");
		// keyboard: Right opens the list again, Down/Enter picks the next biome, Escape stops typing
		key(ctx, InputConstants.KEY_UP);
		key(ctx, InputConstants.KEY_UP);
		key(ctx, InputConstants.KEY_UP);
		key(ctx, InputConstants.KEY_RIGHT);
		check(ctx.computeOnClient(mc -> HOST.apply(mc).depth()) == 2, "Right on Biome opens the list");
		key(ctx, InputConstants.KEY_ESCAPE);
		check(ctx.computeOnClient(mc -> HOST.apply(mc).depth()) == 1, "Escape closes it");
		click(ctx, HOST, 0, find(ctx, HOST, 0, key("gui.done")));
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof CreateWorldScreen
				&& ui(mc).getSettings().selectedDimensions().overworld().getBiomeSource().possibleBiomes().stream().anyMatch(b -> b.is(Biomes.DESERT))),
				"Done makes a desert world");
	}

	private static void resourcePacks(ClientGameTestContext ctx) {
		ctx.setScreen(BackroomsTitleScreen::new);
		ctx.waitTicks(3);
		click(ctx, TITLE, 0, 2);
		click(ctx, TITLE, 1, find(ctx, TITLE, 1, key("menu.backrooms.resource_packs")));
		ctx.waitFor(mc -> mc.gui.screen() instanceof PackSelectionScreen && styled(mc), 200);
		List<String> sel0 = ctx.computeOnClient(mc -> packs(mc, true));
		System.out.println("[world-setup] resource packs selected " + sel0 + " available " + ctx.computeOnClient(mc -> packs(mc, false)));
		away(ctx);
		Qa.shot(ctx, "setup-16-resourcepacks");
		int prog = find(ctx, HOST, 0, s -> s.equals("Programmer Art"));
		check(prog > 0, "Programmer Art is listed");
		click(ctx, HOST, 0, prog);
		check(ctx.computeOnClient(mc -> packs(mc, true).contains("programmer_art")), "clicking Programmer Art selects it");
		// the hovered selected pack shows arrows; the down arrow moves it below the next movable pack
		int row = ctx.computeOnClient(mc -> 1 + packs(mc, true).indexOf("programmer_art"));
		hover(ctx, HOST, 0, row);
		Qa.shot(ctx, "setup-17-resourcepacks-selected");
		boolean canDown = ctx.computeOnClient(mc -> {
			PackSelectionModel model = (PackSelectionModel) field(mc.gui.screen(), "model");
			return model.getSelected().filter(e -> e.getId().equals("programmer_art")).findFirst().map(PackSelectionModel.Entry::canMoveDown).orElse(false);
		});
		if (canDown) {
			// the row's box is {x - 2, y - 2, width + 2, h}; the down arrow is centred 6 px in from the column's right
			int[] box = ctx.computeOnClient(mc -> HOST.apply(mc).itemBox(mc.font, 0, row));
			int i0 = ctx.computeOnClient(mc -> packs(mc, true).indexOf("programmer_art"));
			clickAt(ctx, box[0] + box[2] - 6, box[1] + 5);
			int i1 = ctx.computeOnClient(mc -> packs(mc, true).indexOf("programmer_art"));
			check(i1 == i0 + 1, "clicking the down arrow moves the pack down (" + i0 + " -> " + i1 + ")");
			hover(ctx, HOST, 0, row + 1);
			ctx.getInput().holdKey(InputConstants.KEY_LSHIFT);
			ctx.getInput().pressKey(InputConstants.KEY_UP);
			ctx.getInput().releaseKey(InputConstants.KEY_LSHIFT);
			ctx.waitTicks(3);
			int i2 = ctx.computeOnClient(mc -> packs(mc, true).indexOf("programmer_art"));
			check(i2 == i0, "Shift+Up moves the hovered pack back up (" + i1 + " -> " + i2 + ")");
		} else {
			System.out.println("[world-setup] programmer art can't move down: " + ctx.computeOnClient(mc -> packs(mc, true)));
		}
		int at = ctx.computeOnClient(mc -> 1 + packs(mc, true).indexOf("programmer_art"));
		click(ctx, HOST, 0, at);
		check(ctx.computeOnClient(mc -> packs(mc, true)).equals(sel0), "clicking it again unselects it, back to " + sel0);
		guiScale4(ctx, "setup-18-resourcepacks-guiscale4");
		click(ctx, HOST, 0, ctx.computeOnClient(mc -> HOST.apply(mc).size(0) - 1));
		ctx.waitFor(mc -> mc.gui.screen() instanceof BackroomsTitleScreen, 600);
		check(true, "Done returns to the title screen");
	}

	// ---------- in a world ----------
	static void inWorld(ClientGameTestContext ctx, TestSingleplayerContext world) {
		CTX = ctx;
		section("in-world game rules", () -> {
			// the rules are only sent to operators
			world.getServer().runOnServer(server -> {
				var p = server.getPlayerList().getPlayers().getFirst();
				server.getPlayerList().op(p.nameAndId());
			});
			ctx.waitTicks(10);
			boolean server0 = world.getServer().computeOnServer(s -> s.getGameRules().get(GameRules.KEEP_INVENTORY));
			ctx.setScreen(() -> new InWorldGameRulesScreen(Qa.mc().player.connection, r -> Qa.mc().gui.setScreen(null), null));
			ctx.waitFor(mc -> mc.gui.screen() instanceof InWorldGameRulesScreen && styled(mc), 200);
			check(true, "the in-world game rules are restyled once the server's rules arrive");
			away(ctx);
			Qa.shot(ctx, "setup-19-ingame-gamerules");
			int player = find(ctx, HOST, 0, category(ctx, GameRuleCategory.PLAYER));
			click(ctx, HOST, 0, player);
			click(ctx, HOST, 1, find(ctx, HOST, 1, key("gamerule.minecraft.keep_inventory")));
			Qa.shot(ctx, "setup-20-ingame-gamerules-player");
			click(ctx, HOST, 0, ctx.computeOnClient(mc -> HOST.apply(mc).size(0) - 2));
			ctx.waitTicks(10);
			boolean server1 = world.getServer().computeOnServer(s -> s.getGameRules().get(GameRules.KEEP_INVENTORY));
			check(server1 != server0 && ctx.computeOnClient(mc -> mc.gui.screen() == null), "Done sends the changed rule to the server");
			world.getServer().runCommand("gamerule keep_inventory " + server0);
		});
	}
}
