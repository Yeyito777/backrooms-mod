package com.yeyito.backrooms.client;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** Client settings of our own (config/backrooms.properties). */
public final class BackroomsConfig {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("backrooms.properties");
	private static Properties props;

	private BackroomsConfig() {}

	private static Properties props() {
		if (props == null) {
			props = new Properties();
			if (Files.exists(FILE)) {
				try (Reader r = Files.newBufferedReader(FILE)) {
					props.load(r);
				} catch (IOException ignored) {
				}
			}
		}
		return props;
	}

	/** The first-launch brightness calibration has been done. */
	public static boolean calibrated() {
		return Boolean.parseBoolean(props().getProperty("calibrated", "false"));
	}

	public static void setCalibrated(boolean value) {
		props().setProperty("calibrated", Boolean.toString(value));
		try (Writer w = Files.newBufferedWriter(FILE)) {
			props.store(w, "Backrooms");
		} catch (IOException ignored) {
		}
	}
}
