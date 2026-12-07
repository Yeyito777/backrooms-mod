package com.yeyito.backrooms.client.menu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Death screen (design/death/): the camera stays put while the whole view dims and the light stutters, into full
 * black; then the cause of death at 2x, then Spectate / Title Screen as the title screen's text list. No respawning:
 * Spectate respawns into spectator mode where you fell (NoRespawn). Extends vanilla's so the respawn packet closes it.
 */
public class BackroomsDeathScreen extends DeathScreen {
	private static final long FRAME_MS = 125; // the mockup's 8 fps
	private static final int HOLD = 6, DARK = 5;
	/** (overall level, ceiling light) per frame, from design/tools/death.py. */
	private static final float[][] STEPS = {{0.9f, 1.0f}, {0.8f, 0.15f}, {0.75f, 1.0f}, {0.62f, 0.9f}, {0.55f, 0.05f}, {0.5f, 0.7f},
			{0.38f, 0.0f}, {0.33f, 0.5f}, {0.22f, 0.0f}, {0.18f, 0.25f}, {0.1f, 0.0f}, {0.06f, 0.08f}, {0.02f, 0.0f}};
	private static final float[] WORDS = {0.3f, 0.65f, 1f}, LIST = {0.35f, 0.7f, 1f};
	private static final int WORDS_AT = HOLD + STEPS.length + DARK, LIST_AT = WORDS_AT + 6;

	private final LocalPlayer player;
	private final String cause;
	private final ColumnMenu menu;
	private long openedAt = -1;
	private boolean spectating;

	public BackroomsDeathScreen(@Nullable Component causeOfDeath, LocalPlayer player) {
		super(causeOfDeath, true, player);
		this.player = player;
		this.cause = secondPerson(causeOfDeath);
		menu = new ColumnMenu(new MenuColumn()
				.add(MenuItem.action(Component.translatable("menu.backrooms.spectate"), this::spectate))
				.add(MenuItem.action(Component.translatable("deathScreen.titleScreen"), this::quit)));
	}

	/** "Steve bled out" -> "You bled out." Works off the English pattern; other languages keep vanilla's line. */
	static String secondPerson(@Nullable Component cause) {
		if (cause == null) return Component.translatable("menu.backrooms.you_died").getString();
		String text = cause.getString();
		if (cause.getContents() instanceof TranslatableContents tc) {
			String pattern = Language.getInstance().getOrDefault(tc.getKey());
			String rest = pattern.startsWith("%1$s ") ? pattern.substring(5) : pattern.startsWith("%s ") ? numbered(pattern.substring(3)) : null;
			if (rest != null && Language.getInstance().getOrDefault("menu.backrooms.you_died").startsWith("You ")) {
				if (rest.startsWith("was ")) rest = "were " + rest.substring(4);
				text = Component.translatableWithFallback("backrooms.you." + tc.getKey(), "You " + rest, tc.getArgs()).getString();
			}
		}
		text = text.strip();
		return text.isEmpty() || ".!?".indexOf(text.charAt(text.length() - 1)) >= 0 ? text : text + ".";
	}

	private static String numbered(String rest) {
		StringBuilder out = new StringBuilder();
		int n = 2, i;
		while ((i = rest.indexOf("%s")) >= 0) {
			out.append(rest, 0, i).append('%').append(n++).append("$s");
			rest = rest.substring(i + 2);
		}
		return out.append(rest).toString();
	}

	private void spectate() {
		if (spectating) return;
		spectating = true;
		player.respawn();
	}

	private void quit() {
		minecraft.getReportingContext().draftReportHandled(minecraft, this, () -> minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true);
	}

	public ColumnMenu menu() {
		return menu;
	}

	public String cause() {
		return cause;
	}

	/** Jump the timeline, for QA. */
	public void skipTo(int frame) {
		openedAt = Util.getMillis() - frame * FRAME_MS;
	}

	private float frame() {
		if (openedAt < 0) openedAt = Util.getMillis();
		return (Util.getMillis() - openedAt) / (float) FRAME_MS;
	}

	@Override
	protected void init() {
		menu.layout(Math.round(width * 40 / 640f), Math.round(height * 150 / 360f), height - 22);
	}

	@Override
	public void tick() {
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		int f = (int) frame();
		float shown;
		if (f < HOLD) shown = 1;
		else if (f < HOLD + STEPS.length) {
			float lvl = STEPS[f - HOLD][0], light = STEPS[f - HOLD][1];
			// the ceiling light is about 60% of the room's light; with it off only the ambient 18% is left
			shown = light >= 1 ? lvl : lvl * (0.61f * light + 0.18f * (1 - light));
		} else shown = 0;
		g.fill(0, 0, width, height, Math.round((1 - shown) * 255) << 24);
	}

	private static float ramp(float[] keys, float t) {
		if (t < 0) return 0;
		int i = (int) t;
		if (i >= keys.length - 1) return keys[keys.length - 1];
		float from = i == 0 ? 0 : keys[i - 1];
		// fade in steps but ease between them, so the text doesn't pop at 8 fps
		return from + (keys[i] - from) * Math.min(1, (t - i) * 2);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		float t = frame();
		float words = ramp(WORDS, t - WORDS_AT), list = ramp(LIST, t - LIST_AT);
		if (words <= 0) return;
		int x = Math.round(width * 40 / 640f), y = Math.round(height * 112 / 360f);
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(2, 2);
		g.text(font, cause, 0, 0, Math.round(words * 255) << 24 | MenuStyle.LIT & 0xFFFFFF, true);
		g.pose().popMatrix();
		if (list <= 0) return;
		menu.alpha = list;
		menu.extract(g, font);
	}

	private boolean live() {
		return frame() >= LIST_AT + 1;
	}

	@Override
	public void mouseMoved(double x, double y) {
		if (live()) menu.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return live() && menu.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return live() && menu.keyPressed(event);
	}
}
