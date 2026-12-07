package com.yeyito.backrooms.client.menu;

import com.mojang.blaze3d.platform.NativeImage;
import com.yeyito.backrooms.client.BackroomsConfig;
import java.io.InputStream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.Nullable;

import static com.yeyito.backrooms.client.menu.MenuStyle.*;

/**
 * First launch: brightness calibration (design/titlescreen/menus/0-brightness). The whole screen is a pixel
 * Burning Ship drawn barely above black; each notch raises the display gamma and uncovers one more escape band.
 * At notch 3 only the hull shows, barely. The chosen notch sets the game's brightness.
 */
public class CalibrationScreen extends Screen {
	public static final int NOTCHES = 14, CORRECT = 2;
	private static final Identifier BANDS = Identifier.fromNamespaceAndPath("backrooms", "textures/gui/calibration/ship_bands.png");
	private static final Identifier FIELD = Identifier.fromNamespaceAndPath("backrooms", "calibration_field");
	private static final int GW = 214, GH = 120;

	private int notch;
	private int shownNotch = -1;
	private byte @Nullable [] bands;
	private @Nullable DynamicTexture field;
	private boolean dragging;
	private final Runnable onDone;

	public CalibrationScreen(Runnable onDone) {
		super(Component.translatable("menu.backrooms.calibration"));
		this.onDone = onDone;
	}

	/** The screen shown on first launch before the title. */
	public static CalibrationScreen firstLaunch() {
		return new CalibrationScreen(() -> net.minecraft.client.Minecraft.getInstance().gui.setScreen(new BackroomsTitleScreen()));
	}

	public void setNotch(int notch) {
		this.notch = Math.max(0, Math.min(NOTCHES - 1, notch));
	}

	@Override
	protected void init() {
		if (bands == null) {
			notch = (int) Math.round(minecraft.options.gamma().get() * (NOTCHES - 1));
			try (InputStream in = minecraft.getResourceManager().open(BANDS); NativeImage img = NativeImage.read(in)) {
				bands = new byte[GW * GH];
				for (int y = 0; y < GH; y++)
					for (int x = 0; x < GW; x++) bands[y * GW + x] = (byte) (img.getPixel(x, y) & 0xFF);
			} catch (Exception e) {
				bands = new byte[GW * GH];
				java.util.Arrays.fill(bands, (byte) 255);
			}
			field = new DynamicTexture(() -> "backrooms calibration", GW, GH, true);
			minecraft.getTextureManager().register(FIELD, field);
		}
	}

	/** menus.py ship_frame: background and bands brightened by the gamma of this notch. */
	private void paint() {
		if (field == null || bands == null || shownNotch == notch) return;
		shownNotch = notch;
		double g = 0.6 + notch / (double) (NOTCHES - 1) * 2.6;
		double bg = 255 * Math.pow(2 / 255.0, 1 / g);
		int shown = notch - CORRECT;
		double amp = 6.0 + 1.5 * Math.max(0, notch - CORRECT);
		NativeImage px = field.getPixels();
		for (int y = 0; y < GH; y++) {
			for (int x = 0; x < GW; x++) {
				int b = bands[y * GW + x] & 0xFF;
				double v = bg + (b <= shown ? amp * (1 - 0.055 * Math.min(b, 11)) : 0);
				int c = (int) Math.max(0, Math.min(255, v));
				px.setPixel(x, y, ARGB.color(255, c, c, c));
			}
		}
		field.upload();
	}

	@Override
	public void removed() {
		minecraft.getTextureManager().release(FIELD);
		field = null;
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	private int gy(int y) {
		return Math.round(height * y / 360f);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		g.fill(0, 0, width, height, 0xFF000000);
		paint();
		float cell = Math.max(height / (float) GH, width / (float) GW);
		int w = Math.round(GW * cell), h = Math.round(GH * cell);
		g.blit(RenderPipelines.GUI_TEXTURED, FIELD, (width - w) / 2, (height - h) / 2, 0, 0, w, h, GW, GH, GW, GH, 0xFFFFFFFF);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		String msg = Component.translatable("menu.backrooms.calibration.message").getString();
		g.text(font, msg, width / 2 - font.width(msg) / 2, gy(214), GRAY, true);
		int x = notchX0(), y = gy(234);
		for (int k = 0; k < NOTCHES; k++) {
			if (k == notch) g.fill(x, y, x + 5, y + 9, LIT);
			else g.fill(x, y + 2, x + 5, y + 7, k < notch ? GRAY : DIM);
			x += 8;
		}
		String c = Component.translatable("menu.backrooms.continue").getString();
		int cx = width / 2 - font.width(c) / 2, cy = gy(262);
		boolean lit = overContinue(mouseX, mouseY);
		g.text(font, c, cx, cy, lit ? LIT : GRAY, true);
		if (lit) g.fill(cx - 8, cy + 3, cx - 4, cy + 5, LIT);
	}

	private int notchX0() {
		return width / 2 - (NOTCHES * 5 + (NOTCHES - 1) * 3) / 2;
	}

	private int notchAt(double mx) {
		return (int) Math.floor((mx - notchX0() + 1.5) / 8);
	}

	private boolean overNotches(double mx, double my) {
		int y = gy(234);
		return my >= y - 3 && my < y + 12 && mx >= notchX0() - 3 && mx < notchX0() + NOTCHES * 8;
	}

	private boolean overContinue(double mx, double my) {
		String c = Component.translatable("menu.backrooms.continue").getString();
		int cx = width / 2 - font.width(c) / 2, cy = gy(262);
		return mx >= cx - 10 && mx < cx + font.width(c) + 4 && my >= cy - 3 && my < cy + 11;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() != 0) return false;
		if (overNotches(event.x(), event.y())) {
			step(notchAt(event.x()) - notch);
			dragging = true;
			return true;
		}
		if (overContinue(event.x(), event.y())) {
			done();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!dragging) return false;
		step(notchAt(event.x()) - notch);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return false;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		step(scrollY > 0 ? 1 : scrollY < 0 ? -1 : 0);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isLeft()) step(-1);
		else if (event.isRight()) step(1);
		else if (event.isConfirmation()) done();
		else return super.keyPressed(event);
		return true;
	}

	private void step(int d) {
		int n = Math.max(0, Math.min(NOTCHES - 1, notch + d));
		if (n != notch) {
			notch = n;
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f, 0.25f));
		}
	}

	private void done() {
		minecraft.options.gamma().set(notch / (double) (NOTCHES - 1));
		minecraft.options.save();
		BackroomsConfig.setCalibrated(true);
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
		onDone.run();
	}
}
