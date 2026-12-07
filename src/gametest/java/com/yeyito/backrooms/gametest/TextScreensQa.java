package com.yeyito.backrooms.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CommandBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.JigsawBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.StructureBlockEditScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.JigsawBlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.reporting.ChatReportScreen;
import net.minecraft.client.gui.screens.reporting.ChatSelectionScreen;
import net.minecraft.client.gui.screens.reporting.ReportReasonSelectionScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;

/**
 * Text screens lane: the operator block editors (WidgetSkin plain restyle), signs, books, advancements, statistics,
 * social and report screens. Everything is driven by the real mouse and keyboard; "text: ..." PASS/FAIL lines.
 */
final class TextScreensQa {
	private TextScreensQa() {}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode creative @a");
		ctx.waitTicks(5);
		section("sign", () -> sign(ctx, world, false));
		section("hanging sign", () -> sign(ctx, world, true));
		section("book and quill", () -> bookEdit(ctx, world));
		section("written book", () -> bookView(ctx, world));
		section("lectern", () -> lectern(ctx, world));
		section("advancements", () -> advancements(ctx, world));
		section("statistics", () -> statistics(ctx, world));
		section("social interactions", () -> social(ctx));
		section("friends", () -> friends(ctx));
		section("reporting", () -> reporting(ctx));
		section("command block", () -> commandBlock(ctx, world));
		section("structure block", () -> structureBlock(ctx, world));
		section("jigsaw", () -> jigsaw(ctx, world));
		section("test blocks", () -> testBlocks(ctx, world));
		ctx.setScreen(() -> null);
		world.getServer().runCommand("gamemode survival @a");
		ctx.waitTicks(5);
	}

	private static void section(String name, Runnable body) {
		try {
			body.run();
		} catch (Throwable t) {
			ClickQa.check(false, "text: " + name + " threw " + t);
		}
	}

	// ---------- signs ----------
	private static void sign(ClientGameTestContext ctx, TestSingleplayerContext world, boolean hanging) {
		BlockPos pos = place(ctx, world, hanging ? Blocks.OAK_HANGING_SIGN : Blocks.OAK_SIGN, 2);
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			SignBlockEntity sign = (SignBlockEntity) p.level().getBlockEntity(pos);
			((SignBlock) sign.getBlockState().getBlock()).openTextEdit(p, sign, SignTextSlot.FRONT);
		});
		Class<?> type = hanging ? HangingSignEditScreen.class : SignEditScreen.class;
		ctx.waitFor(mc -> type.isInstance(mc.gui.screen()), 100);
		ctx.waitTicks(3);
		String tag = hanging ? "hanging sign" : "sign";
		ctx.getInput().typeChars("Exit");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		ctx.getInput().typeChars("this way");
		// click the last line with the mouse, then type there
		int[] last = ctx.computeOnClient(mc -> {
			Screen s = mc.gui.screen();
			for (int y = s.height - 1; y >= 0; y--) if (lineAt(s, s.width / 2, y) == 3) return new int[]{s.width / 2, y - 2};
			throw new IllegalStateException("no line 3");
		});
		click(ctx, last);
		ctx.getInput().typeChars("-> 0");
		ctx.waitTicks(3);
		moveTo(ctx, centre(ctx, w -> w instanceof Button b && b.getMessage().getString().equals(CommonComponents.GUI_DONE.getString())));
		Qa.shot(ctx, hanging ? "text-sign-2-hanging" : "text-sign-1-standing");
		if (!hanging) guiScale4(ctx, "text-sign-1-standing-gui4");
		click(ctx, w -> w instanceof Button b && b.getMessage().getString().equals(CommonComponents.GUI_DONE.getString()));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Done closes the " + tag + " editor");
		ctx.waitTicks(5);
		String[] lines = world.getServer().computeOnServer(server -> {
			SignBlockEntity sign = (SignBlockEntity) server.getPlayerList().getPlayers().get(0).level().getBlockEntity(pos);
			String[] out = new String[4];
			for (int i = 0; i < 4; i++) out[i] = sign.getText(SignTextSlot.FRONT).getMessages(false).get(i).getString();
			return out;
		});
		ClickQa.check("Exit".equals(lines[0]) && "this way".equals(lines[1]) && "-> 0".equals(lines[3]),
				"text: typed lines (keys + a mouse click on line 4) reach the server's " + tag + " " + java.util.Arrays.toString(lines));
	}

	private static int lineAt(Screen s, double x, double y) {
		try {
			return (int) s.getClass().getMethod("backrooms$lineAt", double.class, double.class).invoke(s, x, y);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	// ---------- books ----------
	private static final Predicate<GuiEventListener> FORWARD = w -> w instanceof PageButton p && p.getMessage().getString().equals(
			net.minecraft.network.chat.Component.translatable("book.page_button.next").getString());
	private static final Predicate<GuiEventListener> DONE = w -> w instanceof Button b && !(w instanceof PageButton)
			&& b.getMessage().getString().equals(CommonComponents.GUI_DONE.getString());

	private static void bookEdit(ClientGameTestContext ctx, TestSingleplayerContext world) {
		int slot = ctx.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		world.getServer().runCommand("item replace entity @a hotbar." + slot + " with writable_book");
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> mc.player.openItemGui(mc.player.getMainHandItem(), InteractionHand.MAIN_HAND));
		ctx.waitFor(mc -> mc.gui.screen() instanceof BookEditScreen, 100);
		ctx.waitTicks(3);
		ctx.getInput().typeChars("Day 3. The hum never stops.");
		click(ctx, FORWARD);
		ClickQa.check(ctx.computeOnClient(mc -> Qa.field(mc.gui.screen(), "currentPage")) == 1, "text: the book's forward arrow turns to a new page");
		ctx.getInput().typeChars("Found a door.");
		ctx.waitTicks(3);
		moveTo(ctx, centre(ctx, FORWARD));
		Qa.shot(ctx, "text-book-1-edit");
		guiScale4(ctx, "text-book-1-edit-gui4");
		// Sign: the title screen, then Cancel back
		click(ctx, w -> w instanceof Button b && b.getMessage().getString().equals(net.minecraft.network.chat.Component.translatable("book.signButton").getString()));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BookSignScreen), "text: Sign opens the signing page");
		ctx.getInput().typeChars("Notes");
		ctx.waitTicks(3);
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-book-2-sign");
		click(ctx, w -> w instanceof Button b && b.getMessage().getString().equals(CommonComponents.GUI_CANCEL.getString()));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof BookEditScreen), "text: Cancel on the signing page goes back to the book");
		click(ctx, DONE);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Done closes the book and quill");
		ctx.waitTicks(5);
		int pages = world.getServer().computeOnServer(server -> {
			var book = server.getPlayerList().getPlayers().get(0).getInventory().getItem(slot).get(DataComponents.WRITABLE_BOOK_CONTENT);
			return book == null ? -1 : book.pages().size();
		});
		ClickQa.check(pages == 2, "text: the server's book has the 2 written pages (" + pages + ")");
		world.getServer().runCommand("item replace entity @a hotbar." + slot + " with air");
	}

	private static final String WRITTEN = "written_book[written_book_content={title:\"Notes\",author:\"M.E.G.\",pages:["
			+ "\"Day 3. The hum never stops. The carpet is wet in places where nothing has spilled.\","
			+ "\"The lights flicker when you look away. Count the doors; the count changes.\","
			+ "\"If you are reading this, keep walking. Do not run.\"]}]";

	private static void bookView(ClientGameTestContext ctx, TestSingleplayerContext world) {
		int slot = ctx.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
		world.getServer().runCommand("item replace entity @a hotbar." + slot + " with " + WRITTEN);
		ctx.waitTicks(5);
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			p.openItemGui(p.getMainHandItem(), InteractionHand.MAIN_HAND);
		});
		ctx.waitFor(mc -> mc.gui.screen() instanceof BookViewScreen, 100);
		ctx.waitTicks(3);
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-book-3-view");
		int[] mid = ctx.computeOnClient(mc -> new int[]{mc.gui.screen().width / 2, 80});
		moveTo(ctx, mid);
		ctx.getInput().scroll(-1);
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> Qa.field(mc.gui.screen(), "currentPage")) == 1, "text: the wheel turns the book's page");
		click(ctx, FORWARD);
		ClickQa.check(ctx.computeOnClient(mc -> Qa.field(mc.gui.screen(), "currentPage")) == 2, "text: the forward arrow turns to the last page");
		moveTo(ctx, centre(ctx, DONE));
		Qa.shot(ctx, "text-book-4-view-last");
		guiScale4(ctx, "text-book-4-view-gui4");
		click(ctx, DONE);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Done closes the book");
		world.getServer().runCommand("item replace entity @a hotbar." + slot + " with air");
	}

	private static void lectern(ClientGameTestContext ctx, TestSingleplayerContext world) {
		BlockPos pos = place(ctx, world, Blocks.LECTERN, 2);
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			LecternBlockEntity lectern = (LecternBlockEntity) p.level().getBlockEntity(pos);
			try {
				ItemStack book = net.minecraft.commands.arguments.item.ItemArgument.item(net.minecraft.commands.Commands.createValidationContext(server.registryAccess()))
						.parse(new com.mojang.brigadier.StringReader(WRITTEN)).createItemStack(1);
				p.level().setBlockAndUpdate(pos, lectern.getBlockState().setValue(net.minecraft.world.level.block.LecternBlock.HAS_BOOK, true));
				lectern = (LecternBlockEntity) p.level().getBlockEntity(pos);
				lectern.setBook(book);
				p.openMenu(lectern);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		ctx.waitFor(mc -> mc.gui.screen() instanceof LecternScreen, 100);
		ctx.waitTicks(5);
		click(ctx, FORWARD);
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> Qa.field(mc.gui.screen(), "currentPage")) == 1, "text: the lectern's forward arrow turns its page");
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-book-5-lectern");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Escape closes the lectern");
	}

	// ---------- advancements ----------
	private static Object get(Object o, String name) {
		try {
			Class<?> c = o.getClass();
			while (c != null) {
				try {
					java.lang.reflect.Field f = c.getDeclaredField(name);
					f.setAccessible(true);
					return f.get(o);
				} catch (NoSuchFieldException e) {
					c = c.getSuperclass();
				}
			}
			throw new IllegalStateException("no field " + name);
		} catch (IllegalAccessException e) {
			throw new RuntimeException(e);
		}
	}

	private static AdvancementTab selectedTab(Minecraft mc) {
		return (AdvancementTab) get(mc.gui.screen(), "selectedTab");
	}

	private static void advancements(ClientGameTestContext ctx, TestSingleplayerContext world) {
		for (String a : new String[]{"story/root", "story/mine_stone", "story/upgrade_tools", "story/smelt_iron", "adventure/root", "nether/all_potions"}) {
			world.getServer().runCommand("advancement grant @a only minecraft:" + a);
		}
		ctx.waitTicks(10);
		ctx.setScreen(() -> null);
		ctx.getInput().pressKey(o -> o.keyAdvancements);
		ctx.waitFor(mc -> mc.gui.screen() instanceof AdvancementsScreen, 100);
		ctx.waitTicks(10);
		ClickQa.check(true, "text: L opens advancements");
		boolean hasTabs = ctx.computeOnClient(mc -> selectedTab(mc) != null);
		ClickQa.check(hasTabs, "text: advancements has a selected tab");
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-adv-1-tree");
		// hover the root advancement
		int[] root = ctx.computeOnClient(mc -> {
			AdvancementTab tab = selectedTab(mc);
			AdvancementWidget w = (AdvancementWidget) get(tab, "root");
			int left = Qa.field(mc.gui.screen(), "leftPos"), top = Qa.field(mc.gui.screen(), "topPos");
			int sx = (int) Math.floor((double) get(tab, "scrollX")), sy = (int) Math.floor((double) get(tab, "scrollY"));
			return new int[]{left + 9 + sx + w.getX() + 13, top + 18 + sy + w.getY() + 13};
		});
		moveTo(ctx, root);
		ctx.waitTicks(8);
		ClickQa.check(ctx.computeOnClient(mc -> get(selectedTab(mc), "hovered") != null), "text: hovering an advancement shows its card");
		Qa.shot(ctx, "text-adv-2-hover");
		// drag the tree
		double before = ctx.computeOnClient(mc -> (double) get(selectedTab(mc), "scrollX") + (double) get(selectedTab(mc), "scrollY"));
		boolean canScroll = ctx.computeOnClient(mc -> selectedTab(mc).canScrollHorizontally() || selectedTab(mc).canScrollVertically());
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		for (int k = 1; k <= 6; k++) {
			ctx.getInput().setCursorPos((root[0] - 8 * k) * s, (root[1] - 5 * k) * s);
			ctx.waitTicks(1);
		}
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
		double after = ctx.computeOnClient(mc -> (double) get(selectedTab(mc), "scrollX") + (double) get(selectedTab(mc), "scrollY"));
		ClickQa.check(!canScroll || after != before, "text: dragging pans the advancement tree (" + before + " -> " + after + ")");
		// second tab, clicked
		int tabCount = ctx.computeOnClient(mc -> ((java.util.Map<?, ?>) get(mc.gui.screen(), "tabs")).size());
		if (tabCount > 1) {
			int[] t1 = ctx.computeOnClient(mc -> {
				for (Object o : ((java.util.Map<?, ?>) get(mc.gui.screen(), "tabs")).values()) {
					AdvancementTab tab = (AdvancementTab) o;
					if (tab.getIndex() == 1) {
						int left = Qa.field(mc.gui.screen(), "leftPos"), top = Qa.field(mc.gui.screen(), "topPos");
						return new int[]{left + tab.getType().getX(1) + tab.getType().getWidth() / 2, top + tab.getType().getY(1) + tab.getType().getHeight() / 2};
					}
				}
				throw new IllegalStateException("no tab 1");
			});
			click(ctx, t1);
			ctx.waitTicks(3);
			ClickQa.check(ctx.computeOnClient(mc -> selectedTab(mc).getIndex()) == 1, "text: clicking the second advancement tab selects it");
		}
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-adv-3-tab2");
		guiScale4(ctx, "text-adv-3-tab2-gui4");
		ctx.getInput().pressKey(o -> o.keyAdvancements);
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: L closes advancements");
		ctx.getInput().pressKey(o -> o.keyAdvancements);
		ctx.waitFor(mc -> mc.gui.screen() instanceof AdvancementsScreen, 100);
		ctx.waitTicks(3);
		click(ctx, DONE);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Done closes advancements");
	}

	// ---------- statistics ----------
	private static AbstractWidget findDeep(java.util.List<? extends GuiEventListener> children, Predicate<GuiEventListener> p) {
		for (GuiEventListener l : children) {
			if (p.test(l)) return (AbstractWidget) l;
			if (l instanceof net.minecraft.client.gui.components.events.ContainerEventHandler c) {
				AbstractWidget w = findDeep(c.children(), p);
				if (w != null) return w;
			}
		}
		return null;
	}

	private static int[] centreDeep(ClientGameTestContext ctx, Predicate<GuiEventListener> p) {
		return ctx.computeOnClient(mc -> {
			AbstractWidget w = findDeep(mc.gui.screen().children(), p);
			if (w == null) throw new IllegalStateException("no such widget");
			return new int[]{w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2};
		});
	}

	private static Predicate<GuiEventListener> tab(String key) {
		String label = net.minecraft.network.chat.Component.translatable(key).getString();
		return w -> w instanceof net.minecraft.client.gui.components.TabButton t && t.getMessage().getString().equals(label);
	}

	private static void statistics(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			p.awardStat(net.minecraft.stats.Stats.BLOCK_MINED.get(Blocks.STONE), 12);
			p.awardStat(net.minecraft.stats.Stats.ITEM_CRAFTED.get(net.minecraft.world.item.Items.LANTERN), 1);
			p.awardStat(net.minecraft.stats.Stats.ITEM_PICKED_UP.get(net.minecraft.world.item.Items.STICK), 8);
			p.awardStat(net.minecraft.stats.Stats.ENTITY_KILLED.get(net.minecraft.world.entity.EntityTypes.ZOMBIE), 3);
		});
		ctx.waitTicks(3);
		ctx.setScreen(() -> new StatsScreen(null, Qa.mc().player.getStats()));
		ctx.waitFor(mc -> mc.gui.screen() instanceof StatsScreen s && !(boolean) get(s, "isLoading"), 200);
		ctx.waitTicks(3);
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-stats-1-general");
		guiScale4(ctx, "text-stats-1-general-gui4");
		click(ctx, centreDeep(ctx, tab("stat.itemsButton")));
		ClickQa.check(ctx.computeOnClient(mc -> findDeep(mc.gui.screen().children(), tab("stat.itemsButton")) instanceof net.minecraft.client.gui.components.TabButton t && t.isSelected()),
				"text: clicking the Items tab selects it");
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-stats-2-items");
		click(ctx, centreDeep(ctx, tab("stat.mobsButton")));
		ClickQa.check(ctx.computeOnClient(mc -> findDeep(mc.gui.screen().children(), tab("stat.mobsButton")) instanceof net.minecraft.client.gui.components.TabButton t && t.isSelected()),
				"text: clicking the Mobs tab selects it");
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-stats-3-mobs");
		click(ctx, centreDeep(ctx, DONE));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Done closes statistics");
	}

	// ---------- social, friends, reporting ----------
	private static Predicate<GuiEventListener> button(String key) {
		String label = net.minecraft.network.chat.Component.translatable(key).getString();
		return w -> w instanceof Button b && b.visible && b.getMessage().getString().equals(label);
	}

	private static void social(ClientGameTestContext ctx) {
		ctx.setScreen(() -> new SocialInteractionsScreen());
		ctx.waitFor(mc -> mc.gui.screen() instanceof SocialInteractionsScreen, 100);
		ctx.waitTicks(3);
		click(ctx, button("gui.socialInteractions.tab_hidden"));
		ClickQa.check(ctx.computeOnClient(mc -> String.valueOf(get(mc.gui.screen(), "page"))).equals("HIDDEN"), "text: clicking Hidden switches the social page");
		click(ctx, button("gui.socialInteractions.tab_all"));
		ClickQa.check(ctx.computeOnClient(mc -> String.valueOf(get(mc.gui.screen(), "page"))).equals("ALL"), "text: clicking All switches back");
		click(ctx, w -> w instanceof EditBox);
		ctx.getInput().typeChars("smiler");
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> ((EditBox) find(mc, w -> w instanceof EditBox)).getValue()).equals("smiler"), "text: typing into the social search field");
		moveTo(ctx, centre(ctx, button("gui.socialInteractions.tab_blocked")));
		Qa.shot(ctx, "text-social-1");
		guiScale4(ctx, "text-social-1-gui4");
		click(ctx, centreDeep(ctx, DONE));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Done closes social interactions");
	}

	private static void friends(ClientGameTestContext ctx) {
		ctx.setScreen(() -> new FriendsOverlayScreen(new com.yeyito.backrooms.client.menu.BackroomsPauseScreen()));
		ctx.waitFor(mc -> mc.gui.screen() instanceof FriendsOverlayScreen, 100);
		ctx.waitTicks(10);
		Predicate<GuiEventListener> second = w -> w instanceof net.minecraft.client.gui.components.TabButton t && t.tab() != null
				&& !t.isSelected();
		int[] tab2 = centreDeep(ctx, second);
		click(ctx, tab2);
		ClickQa.check(ctx.computeOnClient(mc -> {
			AbstractWidget w = findDeep(mc.gui.screen().children(), x -> x instanceof net.minecraft.client.gui.components.TabButton);
			return w != null;
		}), "text: the friends overlay has its tabs");
		moveTo(ctx, tab2);
		Qa.shot(ctx, "text-friends-1");
		guiScale4(ctx, "text-friends-1-gui4");
		click(ctx, new int[]{6, 6});
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof com.yeyito.backrooms.client.menu.BackroomsPauseScreen),
				"text: clicking outside the friends panel goes back to the pause menu");
		ctx.setScreen(() -> null);
	}

	private static void reporting(ClientGameTestContext ctx) {
		ctx.setScreen(() -> new ChatReportScreen(null, Qa.mc().getReportingContext(), java.util.UUID.randomUUID()));
		ctx.waitFor(mc -> mc.gui.screen() instanceof ChatReportScreen, 100);
		ctx.waitTicks(3);
		click(ctx, w -> w instanceof net.minecraft.client.gui.components.MultiLineEditBox);
		ctx.getInput().typeChars("Hums at night.");
		click(ctx, w -> w instanceof net.minecraft.client.gui.components.Checkbox);
		ClickQa.check(ctx.computeOnClient(mc -> ((net.minecraft.client.gui.components.Checkbox) find(mc, w -> w instanceof net.minecraft.client.gui.components.Checkbox)).selected()),
				"text: clicking the report's attestation checkbox ticks it");
		moveTo(ctx, centre(ctx, w -> w instanceof Button b && b.getWidth() == 280));
		Qa.shot(ctx, "text-report-1-chat");
		guiScale4(ctx, "text-report-1-chat-gui4");
		// reason list: pick the first reason with the mouse
		int[] reasonButton = ctx.computeOnClient(mc -> {
			int n = 0;
			for (GuiEventListener l : mc.gui.screen().children()) {
				if (l instanceof Button b && b.getWidth() == 280 && n++ == 1) return new int[]{b.getX() + 140, b.getY() + 10};
			}
			throw new IllegalStateException("no reason button");
		});
		click(ctx, reasonButton);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof ReportReasonSelectionScreen), "text: Select Reason opens the reason list");
		int[] first = ctx.computeOnClient(mc -> {
			var list = (net.minecraft.client.gui.components.AbstractSelectionList<?>) find(mc, w -> w instanceof net.minecraft.client.gui.components.AbstractSelectionList<?>);
			var r = ((net.minecraft.client.gui.layouts.LayoutElement) list.children().get(1)).getRectangle();
			return new int[]{r.left() + r.width() / 2, r.top() + r.height() / 2};
		});
		click(ctx, first);
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-report-2-reason");
		click(ctx, centre(ctx, DONE));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof ChatReportScreen), "text: Done on the reason list goes back to the report");
		// chat selection
		click(ctx, centre(ctx, w -> w instanceof Button b && b.getWidth() == 280));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof ChatSelectionScreen), "text: the chat button opens chat selection");
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-report-3-chat-selection");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof ChatReportScreen), "text: Escape on chat selection goes back to the report");
		// leaving a drafted report asks first
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(3);
		String after = ctx.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName());
		ClickQa.check(after.contains("DiscardReportWarningScreen"), "text: leaving a drafted report asks to discard it (" + after + ")");
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-report-4-discard");
		ctx.setScreen(() -> null);
	}

	// ---------- operator blocks ----------
	private static BlockPos place(ClientGameTestContext ctx, TestSingleplayerContext world, net.minecraft.world.level.block.Block block, int dist) {
		BlockPos pos = world.getServer().computeOnServer(server -> {
			ServerPlayer p = server.getPlayerList().getPlayers().get(0);
			BlockPos at = p.blockPosition().relative(p.getDirection().getOpposite(), dist);
			p.level().setBlockAndUpdate(at, block.defaultBlockState());
			return at;
		});
		ctx.waitFor(mc -> mc.level.getBlockState(pos).is(block) && mc.level.getBlockEntity(pos) != null, 100);
		return pos;
	}

	private static void commandBlock(ClientGameTestContext ctx, TestSingleplayerContext world) {
		// operator blocks need an op in creative
		world.getServer().runOnServer(server -> server.getPlayerList().op(new net.minecraft.server.players.NameAndId(
				server.getPlayerList().getPlayers().get(0).getGameProfile())));
		ctx.waitTicks(5);
		BlockPos pos = place(ctx, world, Blocks.COMMAND_BLOCK, 2);
		ctx.runOnClient(mc -> mc.player.openCommandBlock((CommandBlockEntity) mc.level.getBlockEntity(pos)));
		ctx.waitFor(mc -> mc.gui.screen() instanceof CommandBlockEditScreen, 100);
		ctx.waitTicks(3);
		click(ctx, w -> w instanceof EditBox e && e.getWidth() == 300);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen().getFocused() instanceof EditBox e && e.getWidth() == 300),
				"text: clicking the command field focuses it");
		ctx.getInput().typeChars("say backrooms");
		ctx.waitTicks(3);
		moveTo(ctx, centre(ctx, w -> w instanceof Button b && b.getMessage().getString().equals(CommonComponents.GUI_DONE.getString())));
		Qa.shot(ctx, "text-1-command-block");
		guiScale4(ctx, "text-1-command-block-gui4");
		click(ctx, w -> w instanceof Button b && b.getMessage().getString().equals(CommonComponents.GUI_DONE.getString()));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Done closes the command block screen");
		ctx.waitTicks(5);
		String cmd = world.getServer().computeOnServer(server -> ((CommandBlockEntity) server.getPlayerList().getPlayers().get(0).level()
				.getBlockEntity(pos)).getCommandBlock().getCommand());
		ClickQa.check("say backrooms".equals(cmd), "text: the typed command reaches the server (" + cmd + ")");
	}

	private static void structureBlock(ClientGameTestContext ctx, TestSingleplayerContext world) {
		BlockPos pos = place(ctx, world, Blocks.STRUCTURE_BLOCK, 2);
		ctx.runOnClient(mc -> mc.player.openStructureBlock((StructureBlockEntity) mc.level.getBlockEntity(pos)));
		ctx.waitFor(mc -> mc.gui.screen() instanceof StructureBlockEditScreen, 100);
		ctx.waitTicks(3);
		Predicate<GuiEventListener> mode = w -> w instanceof CycleButton<?> c && c.visible && c.getValue() instanceof net.minecraft.world.level.block.state.properties.StructureMode;
		Object before = ctx.computeOnClient(mc -> ((CycleButton<?>) find(mc, mode)).getValue());
		click(ctx, mode);
		Object after = ctx.computeOnClient(mc -> ((CycleButton<?>) find(mc, mode)).getValue());
		ClickQa.check(before != after, "text: clicking the structure block's mode cycles it (" + before + " -> " + after + ")");
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-2-structure-block");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Escape closes the structure block screen");
	}

	private static void jigsaw(ClientGameTestContext ctx, TestSingleplayerContext world) {
		BlockPos pos = place(ctx, world, Blocks.JIGSAW, 2);
		ctx.runOnClient(mc -> mc.player.openJigsawBlock((JigsawBlockEntity) mc.level.getBlockEntity(pos)));
		ctx.waitFor(mc -> mc.gui.screen() instanceof JigsawBlockEditScreen, 100);
		ctx.waitTicks(3);
		moveTo(ctx, centre(ctx, w -> w instanceof Button b && b.getMessage().getString().equals(CommonComponents.GUI_CANCEL.getString())));
		Qa.shot(ctx, "text-3-jigsaw");
		click(ctx, w -> w instanceof Button b && b.getMessage().getString().equals(CommonComponents.GUI_CANCEL.getString()));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Cancel closes the jigsaw screen");
	}

	private static void testBlocks(ClientGameTestContext ctx, TestSingleplayerContext world) {
		BlockPos pos = place(ctx, world, Blocks.TEST_BLOCK, 2);
		ctx.runOnClient(mc -> mc.player.openTestBlock((net.minecraft.world.level.block.entity.TestBlockEntity) mc.level.getBlockEntity(pos)));
		ctx.waitFor(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.TestBlockEditScreen, 100);
		ctx.waitTicks(3);
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-4-test-block");
		click(ctx, w -> w instanceof Button b && b.getMessage().getString().equals(CommonComponents.GUI_CANCEL.getString()));
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Cancel closes the test block screen");
		BlockPos pos2 = place(ctx, world, Blocks.TEST_INSTANCE_BLOCK, 2);
		ctx.runOnClient(mc -> mc.player.openTestInstanceBlock((net.minecraft.world.level.block.entity.TestInstanceBlockEntity) mc.level.getBlockEntity(pos2)));
		ctx.waitFor(mc -> mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.TestInstanceBlockEditScreen, 100);
		ctx.waitTicks(3);
		moveTo(ctx, new int[]{4, 4});
		Qa.shot(ctx, "text-5-test-instance");
		guiScale4(ctx, "text-5-test-instance-gui4");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(3);
		ClickQa.check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "text: Escape closes the test instance screen");
	}

	// ---------- input ----------
	static AbstractWidget find(Minecraft mc, Predicate<GuiEventListener> p) {
		Screen s = mc.gui.screen();
		for (GuiEventListener l : s.children()) if (p.test(l)) return (AbstractWidget) l;
		throw new IllegalStateException("no such widget on " + s.getClass().getSimpleName());
	}

	static int[] centre(ClientGameTestContext ctx, Predicate<GuiEventListener> p) {
		return ctx.computeOnClient(mc -> {
			AbstractWidget w = find(mc, p);
			return new int[]{w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2};
		});
	}

	static void moveTo(ClientGameTestContext ctx, int[] p) {
		double s = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(p[0] * s + s / 2, p[1] * s + s / 2);
		ctx.waitTicks(2);
	}

	static void click(ClientGameTestContext ctx, int[] p) {
		moveTo(ctx, p);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(3);
	}

	static void click(ClientGameTestContext ctx, Predicate<GuiEventListener> p) {
		click(ctx, centre(ctx, p));
	}

	/** The same screen at GUI scale 4 (480 x 270), where layouts can overflow. */
	static void guiScale4(ClientGameTestContext ctx, String name) {
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(4);
			mc.resizeGui();
		});
		ctx.waitTicks(3);
		Qa.shot(ctx, name);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeGui();
		});
		ctx.waitTicks(3);
	}
}
