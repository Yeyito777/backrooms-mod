package com.yeyito.backrooms.client.sound;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.client.menu.BackroomsTitleScreen;
import com.yeyito.backrooms.client.menu.BlackScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.WinScreen;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/**
 * The menus' sound in place of vanilla's menu music (MinecraftMusicMixin mutes that): the fluorescent tubes over the
 * title room humming, a ballast buzzing further off, air in the vents (assets/backrooms/sounds/ambient/menu_hum.ogg,
 * a 24 s loop from tools/uisounds/gen.py). Plays in the Ambient category while no world is loaded and a menu is up;
 * fades in, fades out into the black of loading or connecting, and dips with the title room's light when it cuts out.
 */
public final class MenuAmbience extends AbstractTickableSoundInstance {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(Backrooms.MOD_ID, "ambient.menu.hum");
	private static final SoundEvent EVENT = SoundEvent.createVariableRangeEvent(ID);
	private static final int FADE_IN = 30, FADE_OUT = 16;
	private static @Nullable MenuAmbience current;

	private float fade;

	private MenuAmbience() {
		super(EVENT, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
		looping = true;
		delay = 0;
		volume = 0.0f;
		relative = true;
		attenuation = Attenuation.NONE;
	}

	/** Whether the hum belongs on this screen: a menu with no world behind it, not one of the black in-betweens. */
	public static boolean wanted(Minecraft mc) {
		Screen s = mc.gui.screen();
		return mc.level == null && s != null && !(s instanceof BlackScreen || s instanceof LevelLoadingScreen
				|| s instanceof ConnectScreen || s instanceof ProgressScreen || s instanceof GenericMessageScreen
				|| s instanceof WinScreen);
	}

	/** Every client tick: starts the loop when a menu wants it (and again after a sound reload stopped it). */
	public static void tick(Minecraft mc) {
		if (current != null && (current.isStopped() || !mc.getSoundManager().isActive(current))) current = null;
		if (current == null && wanted(mc)) {
			current = new MenuAmbience();
			mc.getSoundManager().play(current);
		}
	}

	/** Tests: whether the loop is playing in the sound engine. */
	public static boolean playing(Minecraft mc) {
		return current != null && mc.getSoundManager().isActive(current);
	}

	/** Tests: the playing loop's volume (0 when there is none). */
	public static float volumeNow() {
		return current == null || current.isStopped() ? 0f : current.volume;
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		boolean want = wanted(mc);
		fade = want ? Math.min(1f, fade + 1f / FADE_IN) : Math.max(0f, fade - 1f / FADE_OUT);
		if (!want && fade <= 0f) {
			stop();
			return;
		}
		// the tubes over the title room: the hum drops with the light for the moment it cuts out
		float light = BackroomsTitleScreen.roomShowing() ? 0.2f + 0.8f * BackroomsTitleScreen.roomLight() : 1f;
		volume = fade * fade * light;
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}
}
