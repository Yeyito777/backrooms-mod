package com.yeyito.backrooms.client.menu;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.NoticeWithLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.gui.screens.worldselection.OptimizeWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import net.minecraft.world.level.validation.ContentValidationException;
import org.slf4j.Logger;

/**
 * A world's column on the title screen (picked from Singleplayer): Play, its name as a text row, Back Up, Open
 * Folder, Optimize, Re-Create, and Delete with a confirm column. Everything vanilla's Edit World screen and world
 * list do, through the same LevelStorageAccess calls; each action opens the world's storage only while it runs.
 */
final class WorldColumns {
	private static final Logger LOGGER = LogUtils.getLogger();

	private WorldColumns() {}

	static Component t(String key, String fallback) {
		return Component.translatableWithFallback(key, fallback);
	}

	/** reload refreshes the worlds column (a rename or delete changed it). */
	static MenuColumn world(Screen parent, ColumnMenu menu, LevelSummary s, Runnable reload) {
		Minecraft mc = Minecraft.getInstance();
		String id = s.getLevelId();
		EditBox name = new EditBox(mc.font, 200, 12, Component.translatable("selectWorld.enterName"));
		name.setValue(s.getLevelName());
		MenuItem nameItem = MenuItem.field(t("menu.backrooms.name", "Name"), name, null).enabled(s.canEdit());
		nameItem.onCommit(() -> {
			String wanted = name.getValue().trim();
			if (StringUtil.isBlank(wanted)) {
				name.setValue(s.getLevelName());
				return;
			}
			if (wanted.equals(s.getLevelName())) return;
			rename(mc, id, wanted);
			reload.run();
		});
		return new MenuColumn().width(210).fieldX(64)
				.add(MenuItem.action(t("menu.backrooms.play", "Play"), () -> play(mc, parent, s)).enabled(s.primaryActionActive()))
				.add(nameItem)
				.add(MenuItem.action(t("menu.backrooms.back_up", "Back Up"), () -> backUp(mc, parent, id)).enabled(s.canEdit()).gap(7))
				.add(MenuItem.action(t("menu.backrooms.open_folder", "Open Folder"), () -> Blaze3D.openPath(mc.getLevelSource().getLevelPath(id))).enabled(s.canEdit()))
				.add(MenuItem.drill(t("menu.backrooms.optimize", "Optimize"), () -> optimize(mc, parent, menu, id, reload)).enabled(s.canEdit()))
				.add(MenuItem.action(Component.translatable("selectWorld.recreate"), () -> recreate(mc, parent, id)).enabled(s.canRecreate()))
				.add(MenuItem.drill(Component.translatable("selectWorld.delete"), () -> confirmDelete(mc, menu, id, reload)).enabled(s.canDelete()).gap(7))
				.add(MenuItem.action(CommonComponents.GUI_BACK, menu::back));
	}

	static void play(Minecraft mc, Screen parent, LevelSummary s) {
		if (!s.primaryActionActive()) return;
		if (s instanceof LevelSummary.SymlinkLevelSummary) {
			mc.gui.setScreen(NoticeWithLinkScreen.createWorldSymlinkWarningScreen(() -> mc.gui.setScreen(parent)));
			return;
		}
		mc.createWorldOpenFlows().openWorld(s.getLevelId(), () -> mc.gui.setScreen(parent));
	}

	private static void rename(Minecraft mc, String id, String wanted) {
		try (LevelStorageSource.LevelStorageAccess access = mc.getLevelSource().validateAndCreateAccess(id)) {
			access.renameLevel(wanted);
		} catch (Exception e) {
			LOGGER.error("Failed to rename world {}", id, e);
			SystemToast.onWorldAccessFailure(mc, id);
		}
	}

	private static LevelStorageSource.LevelStorageAccess access(Minecraft mc, Screen parent, String id) {
		try {
			return mc.getLevelSource().validateAndCreateAccess(id);
		} catch (ContentValidationException e) {
			LOGGER.warn("{}", e.getMessage());
			mc.gui.setScreen(NoticeWithLinkScreen.createWorldSymlinkWarningScreen(() -> mc.gui.setScreen(parent)));
		} catch (Exception e) {
			LOGGER.error("Failed to access world {}", id, e);
			SystemToast.onWorldAccessFailure(mc, id);
		}
		return null;
	}

	private static void backUp(Minecraft mc, Screen parent, String id) {
		LevelStorageSource.LevelStorageAccess access = access(mc, parent, id);
		if (access == null) return;
		EditWorldScreen.makeBackupAndShowToast(access).whenCompleteAsync((ok, t) -> {
			access.safeClose();
			mc.gui.setScreen(parent);
		}, mc);
	}

	/** Optimize's column, vanilla's backup prompt as rows: back up first or not, and whether to erase cached data. */
	private static MenuColumn optimize(Minecraft mc, Screen parent, ColumnMenu menu, String id, Runnable reload) {
		boolean[] erase = {false};
		return new MenuColumn().width(150)
				.add(MenuItem.action(t("menu.backrooms.back_up_and_optimize", "Back Up and Optimize"), () -> runOptimize(mc, parent, menu, id, true, erase[0], reload)))
				.add(MenuItem.action(t("menu.backrooms.optimize_only", "Optimize Only"), () -> runOptimize(mc, parent, menu, id, false, erase[0], reload)))
				.add(MenuItem.value(Component.translatable("selectWorld.backupEraseCache"),
						() -> (erase[0] ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF).getString(), () -> erase[0] = !erase[0]))
				.add(MenuItem.action(CommonComponents.GUI_CANCEL, menu::back).gap(7));
	}

	private static void runOptimize(Minecraft mc, Screen parent, ColumnMenu menu, String id, boolean backup, boolean erase, Runnable reload) {
		menu.back();
		LevelStorageSource.LevelStorageAccess access = access(mc, parent, id);
		if (access == null) return;
		EditWorldScreen.conditionallyMakeBackupAndShowToast(backup, access).thenAcceptAsync(x -> {
			OptimizeWorldScreen screen = OptimizeWorldScreen.create(mc, done -> {
				access.safeClose();
				mc.gui.setScreen(parent);
				reload.run();
			}, mc.getFixerUpper(), access, erase);
			if (screen == null) {
				access.safeClose();
				SystemToast.onWorldAccessFailure(mc, id);
				mc.gui.setScreen(parent);
			} else {
				mc.gui.setScreen(screen);
			}
		}, mc);
	}

	/** vanilla's WorldSelectionList.recreateWorld, returning to the title screen. */
	private static void recreate(Minecraft mc, Screen parent, String id) {
		try (LevelStorageSource.LevelStorageAccess access = mc.getLevelSource().validateAndCreateAccess(id)) {
			Pair<LevelSettings, WorldCreationContext> settings = mc.createWorldOpenFlows().recreateWorldData(access);
			LevelSettings levelSettings = settings.getFirst();
			WorldCreationContext context = settings.getSecond();
			Path packs = CreateWorldScreen.createTempDataPackDirFromExistingWorld(access.getLevelPath(LevelResource.DATAPACK_DIR), mc);
			context.validate();
			Runnable back = () -> mc.gui.setScreen(parent);
			if (context.options().isOldCustomizedWorld()) {
				mc.gui.setScreen(new ConfirmScreen(ok -> mc.gui.setScreen(ok ? CreateWorldScreen.createFromExisting(mc, back, levelSettings, context, packs) : parent),
						Component.translatable("selectWorld.recreate.customized.title"), Component.translatable("selectWorld.recreate.customized.text"),
						CommonComponents.GUI_PROCEED, CommonComponents.GUI_CANCEL));
			} else {
				mc.gui.setScreen(CreateWorldScreen.createFromExisting(mc, back, levelSettings, context, packs));
			}
		} catch (ContentValidationException e) {
			LOGGER.warn("{}", e.getMessage());
			mc.gui.setScreen(NoticeWithLinkScreen.createWorldSymlinkWarningScreen(() -> mc.gui.setScreen(parent)));
		} catch (Exception e) {
			LOGGER.error("Unable to recreate world", e);
			mc.gui.setScreen(new AlertScreen(() -> mc.gui.setScreen(parent), Component.translatable("selectWorld.recreate.error.title"),
					Component.translatable("selectWorld.recreate.error.text")));
		}
	}

	private static MenuColumn confirmDelete(Minecraft mc, ColumnMenu menu, String id, Runnable reload) {
		return new MenuColumn().width(90)
				.add(MenuItem.action(t("menu.backrooms.delete_forever", "Delete Forever"), () -> {
					try (LevelStorageSource.LevelStorageAccess access = mc.getLevelSource().createAccess(id)) {
						access.deleteLevel();
					} catch (Exception e) {
						LOGGER.error("Failed to delete world {}", id, e);
						SystemToast.onWorldDeleteFailure(mc, id);
					}
					menu.back();
					menu.back();
					reload.run();
				}))
				.add(MenuItem.action(CommonComponents.GUI_CANCEL, menu::back));
	}
}
