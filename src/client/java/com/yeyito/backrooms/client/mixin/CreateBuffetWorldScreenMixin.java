package com.yeyito.backrooms.client.mixin;

import com.ibm.icu.text.Collator;
import com.yeyito.backrooms.client.menu.MenuColumn;
import com.yeyito.backrooms.client.menu.MenuHost;
import com.yeyito.backrooms.client.menu.MenuItem;
import com.yeyito.backrooms.client.menu.StyledMenuScreen;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.CreateBuffetWorldScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Single Biome customization as a text column: Biome (its value, drilling right to Search and every biome; clicking
 * one picks it), Done / Cancel. Typing anywhere searches the biomes.
 */
@Mixin(CreateBuffetWorldScreen.class)
public abstract class CreateBuffetWorldScreenMixin extends Screen implements StyledMenuScreen {
	@Shadow @Final private Consumer<Holder<Biome>> applySettings;
	@Shadow @Final private Registry<Biome> biomes;
	@Shadow private Holder<Biome> biome;

	@Unique private @Nullable MenuHost backrooms$host;
	@Unique private final MenuColumn backrooms$list = new MenuColumn();
	@Unique private @Nullable EditBox backrooms$search;
	@Unique private @Nullable MenuItem backrooms$searchItem;
	@Unique private @Nullable MenuItem backrooms$biomeItem;
	@Unique private int backrooms$searchX;

	protected CreateBuffetWorldScreenMixin(Component title) {
		super(title);
	}

	@Override
	public @Nullable MenuHost backrooms$host() {
		return backrooms$host;
	}

	@Unique
	private static Component backrooms$name(Holder<Biome> biome) {
		Identifier id = biome.unwrapKey().map(k -> k.identifier()).orElse(null);
		if (id == null) return Component.literal("?");
		String key = id.toLanguageKey("biome");
		return Language.getInstance().has(key) ? Component.translatable(key) : Component.literal(id.toString());
	}

	@Unique
	private void backrooms$build() {
		Component searchLabel = Component.translatableWithFallback("menu.backrooms.search", "Search");
		EditBox search = backrooms$search = new EditBox(font, 200, 12, searchLabel);
		search.setResponder(this::backrooms$filter);
		backrooms$searchItem = MenuItem.field(searchLabel, search, null);
		backrooms$searchX = font.width(searchLabel) + 14;
		MenuColumn root = new MenuColumn().width(190);
		backrooms$biomeItem = MenuItem.value(Component.translatableWithFallback("menu.backrooms.biome", "Biome"), () -> backrooms$name(biome).getString(), () -> {})
				.opens(() -> {
					backrooms$filter(search.getValue());
					return backrooms$list;
				});
		root.add(backrooms$biomeItem);
		root.add(MenuItem.action(CommonComponents.GUI_DONE, () -> {
			applySettings.accept(biome);
			onClose();
		}).gap(7));
		root.add(MenuItem.action(CommonComponents.GUI_CANCEL, this::onClose));
		backrooms$host = new MenuHost(title, root);
	}

	@Unique
	private void backrooms$filter(String text) {
		MenuHost host = backrooms$host;
		String q = text.toLowerCase(Locale.ROOT);
		Collator collator = Collator.getInstance(Locale.getDefault());
		List<Holder.Reference<Biome>> shown = biomes.listElements()
				.sorted(Comparator.comparing(b -> backrooms$name(b).getString(), collator))
				.filter(b -> q.isEmpty() || backrooms$name(b).getString().toLowerCase(Locale.ROOT).contains(q))
				.toList();
		MenuColumn col = backrooms$list;
		col.items().clear();
		col.width(170).fieldX(backrooms$searchX);
		col.add(backrooms$searchItem);
		int focus = 0;
		for (Holder.Reference<Biome> b : shown) {
			if (b.equals(biome) || b.value() == biome.value()) focus = col.items().size();
			col.add(MenuItem.action(MenuHost.fit(font, backrooms$name(b), 160), () -> {
				biome = b;
				host.menu.back();
			}).gap(col.items().size() == 1 ? 7 : 0));
		}
		col.startAt(q.isEmpty() ? focus : -1);
		host.menu.refresh(col);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$init(CallbackInfo ci) {
		if (backrooms$host == null) backrooms$build();
		backrooms$host.layout(width, height);
	}

	@Inject(method = "repositionElements", at = @At("TAIL"))
	private void backrooms$reposition(CallbackInfo ci) {
		if (backrooms$host != null) backrooms$host.layout(width, height);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		MenuHost.backdrop(g, width, height);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		backrooms$host.extract(g, font);
	}

	@Override
	public void mouseMoved(double x, double y) {
		backrooms$host.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return backrooms$host.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return backrooms$host.mouseScrolled(font, x, y, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return backrooms$host.keyPressed(event, this::onClose);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		MenuHost host = backrooms$host;
		// typing anywhere searches the biomes
		if (!host.menu.isEditing() && event.isAllowedChatCharacter() && event.codepoint() != ' ') {
			if (!host.menu.isShowing(backrooms$list)) {
				host.menu.closeAll();
				host.menu.activate(host.menu.rootItem(0));
			}
			host.menu.edit(backrooms$searchItem);
			backrooms$search.moveCursorToEnd(false);
		}
		return host.charTyped(event);
	}
}
