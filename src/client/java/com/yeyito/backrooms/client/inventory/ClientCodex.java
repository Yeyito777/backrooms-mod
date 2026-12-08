package com.yeyito.backrooms.client.inventory;

import com.yeyito.backrooms.Backrooms;
import com.yeyito.backrooms.codex.Codex;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * The Codex as this game install knows it: every entry found in any world, in the order found, one key per line in
 * {@code backrooms/codex.txt} under the game directory. It carries over between runs; the server is told it on
 * joining and reports new finds back (Codex.Unlocked), which show a toast.
 */
public final class ClientCodex {
	private static List<String> found;

	private ClientCodex() {}

	public static void init() {
		ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> {
			if (ClientPlayNetworking.canSend(Codex.Known.TYPE)) sender.sendPacket(new Codex.Known(List.copyOf(found())));
		});
		ClientPlayNetworking.registerGlobalReceiver(com.yeyito.backrooms.codex.LevelCatalog.Payload.TYPE,
				(payload, ctx) -> com.yeyito.backrooms.codex.LevelCatalog.set(payload.items()));
		ClientPlayNetworking.registerGlobalReceiver(Codex.Unlocked.TYPE, (payload, ctx) -> {
			// A note's own page toasts; the note as an item would say the same thing twice.
			if (add(payload.key()) && !payload.key().equals("items/note")) Minecraft.getInstance().gui.toastManager().addToast(new CodexToast(CodexTab.entry(payload.key())));
		});
	}

	private static Path file() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("backrooms").resolve("codex.txt");
	}

	public static synchronized List<String> found() {
		if (found == null) {
			found = new ArrayList<>();
			try {
				if (Files.exists(file())) {
					for (String l : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
						l = l.strip();
						if (!l.isEmpty() && !found.contains(l)) found.add(l);
					}
				}
			} catch (IOException e) {
				Backrooms.LOGGER.warn("Could not read the Codex: {}", e.toString());
			}
		}
		return found;
	}

	/** Records a find; true when it is new to this install. */
	public static synchronized boolean add(String key) {
		if (found().contains(key)) return false;
		found.add(key);
		save();
		return true;
	}

	/** Forgets everything (tests). */
	public static synchronized void clear() {
		found = new ArrayList<>();
		save();
	}

	private static void save() {
		try {
			Files.createDirectories(file().getParent());
			Path tmp = file().resolveSibling("codex.txt.tmp");
			Files.write(tmp, found, StandardCharsets.UTF_8);
			Files.move(tmp, file(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			Backrooms.LOGGER.warn("Could not save the Codex: {}", e.toString());
		}
	}
}
