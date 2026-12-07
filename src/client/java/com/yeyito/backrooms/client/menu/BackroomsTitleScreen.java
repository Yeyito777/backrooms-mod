package com.yeyito.backrooms.client.menu;

import java.net.UnknownHostException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;

import static com.yeyito.backrooms.client.menu.MenuStyle.*;

/**
 * Title screen, "Last Light" without a title (design/titlescreen/menus/): black, one fluorescent-lit room on the
 * right that flickers and cuts out once per loop, a text menu on the left that drills down to the right.
 * Extends vanilla's so code that checks for the title screen still finds it; none of vanilla's widgets are built.
 */
public class BackroomsTitleScreen extends TitleScreen {
	private static final Identifier ROOM = Identifier.fromNamespaceAndPath("backrooms", "textures/gui/title/room.png");
	/** 48 frames at 12 fps (menus.py PAT): steady, then the tube cuts out for four frames. */
	private static final float[] FLICKER = new float[48];
	private static final ExecutorService PING = Executors.newFixedThreadPool(4, r -> {
		Thread t = new Thread(r, "Backrooms server ping");
		t.setDaemon(true);
		return t;
	});

	static {
		java.util.Arrays.fill(FLICKER, 1.0f);
		FLICKER[27] = 0.1f;
		FLICKER[28] = 0.0f;
		FLICKER[29] = 0.6f;
		FLICKER[30] = 0.05f;
	}

	private final ColumnMenu menu;
	private final ServerStatusPinger pinger = new ServerStatusPinger();
	private final MenuColumn worlds = new MenuColumn().width(110);
	private final MenuColumn servers = new MenuColumn().width(140);
	private ServerList serverList;

	public BackroomsTitleScreen() {
		super(false);
		menu = new ColumnMenu(new MenuColumn()
				.add(MenuItem.drill(Component.translatable("menu.singleplayer"), this::worldsColumn))
				.add(MenuItem.drill(Component.translatable("menu.multiplayer"), this::serversColumn))
				.add(MenuItem.drill(Component.translatable("menu.backrooms.options"), () -> OptionsColumns.categories(this, this::back)))
				.add(MenuItem.action(Component.translatable("menu.backrooms.quit"), () -> minecraft.stop())));
	}

	private void back() {
		menu.back();
	}

	public ColumnMenu menu() {
		return menu;
	}

	@Override
	protected void init() {
		menu.layout(Math.round(width * 40 / 640f), Math.round(height * 150 / 360f), height - 22);
	}

	@Override
	public void added() {
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public void tick() {
		pinger.tick();
	}

	@Override
	public void removed() {
		pinger.removeAll();
	}

	// ---------- singleplayer ----------
	private MenuColumn worldsColumn() {
		fillWorlds(List.of());
		try {
			LevelStorageSource.LevelCandidates candidates = minecraft.getLevelSource().findLevelCandidates();
			minecraft.getLevelSource().loadLevelSummaries(candidates)
					.thenAcceptAsync(this::fillWorlds, minecraft)
					.exceptionally(t -> null);
		} catch (Exception e) {
			// no saves folder yet: just New World / Back
		}
		return worlds;
	}

	private void fillWorlds(List<LevelSummary> levels) {
		worlds.items.clear();
		for (LevelSummary s : levels) {
			worlds.add(MenuItem.action(Component.literal(s.getLevelName()),
							() -> minecraft.createWorldOpenFlows().openWorld(s.getLevelId(), () -> minecraft.gui.setScreen(this)))
					.sub(() -> lastPlayed(s.getLastPlayed()))
					.enabled(!s.isDisabled()));
		}
		worlds.add(MenuItem.action(Component.translatable("menu.backrooms.new_world"),
				() -> CreateWorldScreen.openFresh(minecraft, () -> minecraft.gui.setScreen(this))).gap(levels.isEmpty() ? 0 : 10));
		worlds.add(MenuItem.action(Component.translatable("gui.back"), this::back));
		menu.refresh(worlds);
	}

	static String lastPlayed(long millis) {
		long days = (System.currentTimeMillis() - millis) / 86_400_000L;
		if (days <= 0) return "today";
		if (days == 1) return "yesterday";
		if (days < 7) return days + " days ago";
		if (days < 14) return "last week";
		if (days < 30) return days / 7 + " weeks ago";
		if (days < 60) return "last month";
		if (days < 365) return days / 30 + " months ago";
		return days < 730 ? "last year" : days / 365 + " years ago";
	}

	// ---------- multiplayer ----------
	private MenuColumn serversColumn() {
		serverList = new ServerList(minecraft);
		serverList.load();
		servers.items.clear();
		for (int i = 0; i < serverList.size(); i++) {
			ServerData d = serverList.get(i);
			ping(d);
			servers.add(MenuItem.action(Component.literal(d.name), () -> join(d))
					.sub(() -> motd(d))
					.right((g, font, x, y, hov) -> serverStatus(g, font, d, x, y, hov)));
		}
		servers.add(MenuItem.action(Component.translatable("menu.backrooms.add_server"), this::addServer).gap(serverList.size() == 0 ? 0 : 10));
		servers.add(MenuItem.action(Component.translatable("menu.backrooms.direct_connect"), this::directConnect));
		servers.add(MenuItem.action(Component.translatable("gui.back"), this::back));
		return servers;
	}

	private void ping(ServerData d) {
		if (d.state() != ServerData.State.INITIAL) return;
		d.setState(ServerData.State.PINGING);
		d.motd = Component.empty();
		PING.submit(() -> {
			try {
				pinger.pingServer(d, () -> {}, () -> d.setState(d.protocol == SharedConstants.getCurrentVersion().protocolVersion()
						? ServerData.State.SUCCESSFUL : ServerData.State.INCOMPATIBLE), EventLoopGroupHolder.remote(minecraft.options.useNativeTransport()));
			} catch (UnknownHostException e) {
				d.setState(ServerData.State.UNREACHABLE);
				d.motd = Component.translatable("multiplayer.status.cannot_resolve");
			} catch (Exception e) {
				d.setState(ServerData.State.UNREACHABLE);
				d.motd = Component.translatable("multiplayer.status.cannot_connect");
			}
		});
	}

	private static String motd(ServerData d) {
		if (d.motd == null) return "";
		String s = d.motd.getString();
		int nl = s.indexOf('\n');
		return (nl >= 0 ? s.substring(0, nl) : s).trim();
	}

	private static void serverStatus(GuiGraphicsExtractor g, Font font, ServerData d, int x, int y, boolean hov) {
		String players = d.players != null && d.state() == ServerData.State.SUCCESSFUL ? d.players.online() + "/" + d.players.max() : "";
		g.text(font, players, x + 118 - font.width(players), y, hov ? LIT : FOOT, true);
		int bars = d.state() != ServerData.State.SUCCESSFUL ? 0 : d.ping < 150 ? 4 : d.ping < 300 ? 3 : d.ping < 600 ? 2 : d.ping < 1000 ? 1 : 0;
		int col = bars > 1 ? 0xFF96BE78 : 0xFFBE785A;
		for (int b = 0; b < 4; b++) {
			int h = 2 + b * 2;
			g.fill(x + 124 + b * 3, y + 8 - h, x + 124 + b * 3 + 2, y + 8, b < bars ? col : DIM);
		}
	}

	private void join(ServerData d) {
		ConnectScreen.startConnecting(this, minecraft, ServerAddress.parseString(d.ip), d, false, null);
	}

	private void addServer() {
		ServerData editing = new ServerData(I18n.get("selectServer.defaultName"), "", ServerData.Type.OTHER);
		minecraft.gui.setScreen(new ManageServerScreen(this, Component.translatable("manageServer.add.title"), ok -> {
			if (ok) {
				ServerData hidden = serverList.unhide(editing.ip);
				if (hidden != null) hidden.copyNameIconFrom(editing);
				else serverList.add(editing, false);
				serverList.save();
				menu.back();
				menu.activate(menu.rootItem(1));
			}
			minecraft.gui.setScreen(this);
		}, editing));
	}

	private void directConnect() {
		ServerData editing = new ServerData("", "", ServerData.Type.OTHER);
		minecraft.gui.setScreen(new DirectJoinServerScreen(this, ok -> {
			if (!ok) {
				minecraft.gui.setScreen(this);
				return;
			}
			ServerData known = serverList.get(editing.ip);
			if (known == null) {
				serverList.add(editing, true);
				serverList.save();
				join(editing);
			} else {
				join(known);
			}
		}, editing));
	}

	// ---------- drawing ----------
	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		room(g, width, height, menu.dimsBackground() ? 0.55f : 1f);
	}

	private static long roomDrawn;

	/** The tube's light right now, 0..1 (the menu hum dips with it). */
	public static float roomLight() {
		return FLICKER[(int) (Util.getMillis() / 83 % FLICKER.length)];
	}

	/** Whether the lit room is on screen (drawn in the last few frames). */
	public static boolean roomShowing() {
		return Util.getMillis() - roomDrawn < 250;
	}

	/** The flickering lit room covering the screen, at this much of its light (also behind Create World). */
	public static void room(GuiGraphicsExtractor g, int width, int height, float level) {
		g.fill(0, 0, width, height, 0xFF000000);
		roomDrawn = Util.getMillis();
		float light = roomLight() * level;
		// cover the screen with the 16:9 room, centred
		int w = width, h = Math.round(width * 9 / 16f);
		if (h < height) {
			h = height;
			w = Math.round(height * 16 / 9f);
		}
		int c = Math.round(light * 255);
		g.blit(RenderPipelines.GUI_TEXTURED, ROOM, (width - w) / 2, (height - h) / 2, 0, 0, w, h, 1920, 1080, 1920, 1080, ARGB.color(255, c, c, c));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		menu.extract(g, font);
		String version = "Backrooms " + FabricLoader.getInstance().getModContainer("backrooms").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
		g.text(font, version, 8, height - 10, FOOT, true);
		Component copy = Component.translatable("title.credits");
		g.text(font, copy, width - 8 - font.width(copy), height - 10, FOOT, true);
	}

	// ---------- input ----------
	@Override
	public void mouseMoved(double x, double y) {
		menu.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (menu.mouseClicked(font, event, doubleClick)) return true;
		Component copy = Component.translatable("title.credits");
		if (event.y() >= height - 11 && event.x() >= width - 8 - font.width(copy)) {
			minecraft.gui.setScreen(new CreditsAndAttributionScreen(this));
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return menu.mouseDragged(event, dx, dy) || super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return menu.mouseReleased(event) || super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return menu.mouseScrolled(font, x, y, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return menu.keyPressed(event);
	}

	@Override
	public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
		return menu.charTyped(event) || super.charTyped(event);
	}
}
