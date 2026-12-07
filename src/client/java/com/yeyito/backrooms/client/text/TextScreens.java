package com.yeyito.backrooms.client.text;

import com.yeyito.backrooms.client.menu.WidgetSkin;
import net.minecraft.client.gui.screens.friends.FriendsOverlayScreen;
import net.minecraft.client.gui.screens.reporting.ChatReportScreen;
import net.minecraft.client.gui.screens.reporting.ChatSelectionScreen;
import net.minecraft.client.gui.screens.reporting.NameReportScreen;
import net.minecraft.client.gui.screens.reporting.ReportPlayerScreen;
import net.minecraft.client.gui.screens.reporting.ReportReasonSelectionScreen;
import net.minecraft.client.gui.screens.reporting.SkinReportScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.CommandBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.gui.screens.inventory.JigsawBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.MinecartCommandBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.StructureBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.TestBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.TestInstanceBlockEditScreen;

/** Text screens lane: which vanilla screens take the plain WidgetSkin restyle. */
public final class TextScreens {
	private TextScreens() {}

	public static void init() {
		// signs and books: the dim backdrop and text-item buttons; the page itself is Paper (BookScreensMixin)
		WidgetSkin.register(SignEditScreen.class, HangingSignEditScreen.class, BookViewScreen.class, LecternScreen.class,
				BookEditScreen.class, BookSignScreen.class);
		// advancements (panel style, AdvancementStyle) and statistics: the dim backdrop, text tabs and Done
		WidgetSkin.register(AdvancementsScreen.class, StatsScreen.class);
		// social interactions, the friends overlay and player reporting (panels where vanilla has windows)
		WidgetSkin.register(SocialInteractionsScreen.class, FriendsOverlayScreen.class, ReportPlayerScreen.class,
				ReportReasonSelectionScreen.class, ChatReportScreen.class, NameReportScreen.class, SkinReportScreen.class,
				ChatSelectionScreen.class);
		WidgetSkin.register("net.minecraft.client.gui.screens.reporting.AbstractReportScreen$DiscardReportWarningScreen");
		// operator block editors: plain restyle (their forms keep vanilla's layout)
		WidgetSkin.register(CommandBlockEditScreen.class, MinecartCommandBlockEditScreen.class, StructureBlockEditScreen.class,
				JigsawBlockEditScreen.class, TestBlockEditScreen.class, TestInstanceBlockEditScreen.class);
	}
}
