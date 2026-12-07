package com.yeyito.backrooms.client.mixin;

import com.yeyito.backrooms.client.menu.MenuColumn;
import com.yeyito.backrooms.client.menu.MenuHost;
import com.yeyito.backrooms.client.menu.MenuItem;
import com.yeyito.backrooms.client.menu.StyledMenuScreen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.AbstractGameRulesScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleTypeVisitor;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static com.yeyito.backrooms.client.menu.MenuStyle.MID;

/**
 * Game Rules (Create World > More, and in a world from World Options) as text columns: Search, the rule categories
 * drilling right into their rules (on/off values; numbers typed in place), Done / Cancel. The hovered rule's
 * description runs along the bottom. Typing anywhere searches; results open as a column. Vanilla's screen and list
 * stay underneath (in a world the list only arrives from the server), so applying and discarding are unchanged.
 */
@Mixin(AbstractGameRulesScreen.class)
public abstract class GameRulesScreenMixin extends Screen implements StyledMenuScreen {
	@Shadow @Final protected GameRules gameRules;
	@Shadow protected AbstractGameRulesScreen.@Nullable RuleList ruleList;

	@Shadow protected abstract void onDone();

	@Unique private @Nullable MenuHost backrooms$host;
	@Unique private final Set<GameRule<?>> backrooms$invalid = new HashSet<>();
	@Unique private final MenuColumn backrooms$results = new MenuColumn();
	@Unique private final List<GameRule<?>> backrooms$all = new ArrayList<>();
	@Unique private @Nullable MenuItem backrooms$searchItem;
	@Unique private @Nullable EditBox backrooms$search;
	@Unique private @Nullable MenuColumn backrooms$root;

	protected GameRulesScreenMixin(Component title) {
		super(title);
	}

	@Override
	public @Nullable MenuHost backrooms$host() {
		return backrooms$host;
	}

	@Unique
	private void backrooms$build() {
		GameRules source = ((GameRuleListAccessor) ruleList).backrooms$rules();
		Map<GameRuleCategory, List<GameRule<?>>> byCategory = new TreeMap<>(Comparator.comparing(c -> c.getDescriptionId().toString()));
		source.visitGameRuleTypes(new GameRuleTypeVisitor() {
			@Override
			public void visitBoolean(GameRule<Boolean> rule) {
				byCategory.computeIfAbsent(rule.category(), k -> new ArrayList<>()).add(rule);
			}

			@Override
			public void visitInteger(GameRule<Integer> rule) {
				byCategory.computeIfAbsent(rule.category(), k -> new ArrayList<>()).add(rule);
			}
		});
		Component searchLabel = Component.translatableWithFallback("menu.backrooms.search", "Search");
		EditBox search = backrooms$search = new EditBox(font, 200, 12, searchLabel);
		search.setResponder(this::backrooms$search);
		int rootWidth = 110;
		for (GameRuleCategory c : byCategory.keySet()) rootWidth = Math.max(rootWidth, font.width(c.label()) + 14);
		MenuColumn root = backrooms$root = new MenuColumn().width(rootWidth).fieldX(font.width(searchLabel) + 14);
		MenuItem searchItem = backrooms$searchItem = MenuItem.field(searchLabel, search, null).opens(() -> backrooms$results);
		root.add(searchItem);
		boolean first = true;
		for (Map.Entry<GameRuleCategory, List<GameRule<?>>> e : byCategory.entrySet()) {
			List<GameRule<?>> rules = e.getValue();
			rules.sort(Comparator.comparing(GameRule::getDescriptionId));
			backrooms$all.addAll(rules);
			root.add(MenuItem.drill(e.getKey().label(), () -> backrooms$fill(new MenuColumn(), rules)).gap(first ? 7 : 0));
			first = false;
		}
		root.add(MenuItem.action(CommonComponents.GUI_DONE, this::onDone).enabledIf(backrooms$invalid::isEmpty).gap(7));
		root.add(MenuItem.action(CommonComponents.GUI_CANCEL, this::onClose));
		MenuHost host = backrooms$host = new MenuHost(title, root);
		host.layout(width, height);
		host.menu.edit(searchItem);
	}

	/** Fills col with one row per rule, sized to fit right of the root column. */
	@Unique
	private MenuColumn backrooms$fill(MenuColumn col, List<GameRule<?>> rules) {
		MenuHost host = backrooms$host;
		int labelW = 0;
		for (GameRule<?> r : rules) labelW = Math.max(labelW, font.width(Component.translatable(r.getDescriptionId())));
		int room = host.roomRightOf(MenuHost.left(width) + Math.max(96, backrooms$root.width() + 16));
		int w = Math.max(150, Math.min(room, labelW + 12 + 44));
		col.items().clear();
		col.width(w).fieldX(w - 28).onClose(() -> rules.forEach(backrooms$invalid::remove));
		for (GameRule<?> r : rules) col.add(backrooms$row(r, w - 48));
		return col;
	}

	@Unique
	@SuppressWarnings("unchecked")
	private MenuItem backrooms$row(GameRule<?> rule, int labelMax) {
		Component label = MenuHost.fit(font, Component.translatable(rule.getDescriptionId()), labelMax);
		MenuItem item;
		if (rule.valueClass() == Boolean.class) {
			GameRule<Boolean> b = (GameRule<Boolean>) rule;
			item = MenuItem.value(label, () -> (gameRules.get(b) ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF).getString(),
					() -> gameRules.set(b, !gameRules.get(b), null));
		} else {
			GameRule<Integer> n = (GameRule<Integer>) rule;
			EditBox box = new EditBox(font, 60, 12, label);
			box.setValue(gameRules.getAsString(n));
			box.setResponder(v -> n.deserialize(v).result().ifPresentOrElse(value -> {
				backrooms$invalid.remove(n);
				gameRules.set(n, value, null);
			}, () -> backrooms$invalid.add(n)));
			item = MenuItem.field(label, box, null);
		}
		String descKey = rule.getDescriptionId() + ".description";
		Component desc = Component.translatable(descKey);
		Component def = Component.translatable("editGamerule.default", Component.literal(backrooms$defaultText(rule)));
		return backrooms$host.note(item, () -> ComponentUtils.isTranslationResolvable(desc) ? List.of(desc, def) : List.of(def));
	}

	@Unique
	private static <T> String backrooms$defaultText(GameRule<T> rule) {
		return rule.serialize(rule.defaultValue());
	}

	@Unique
	private void backrooms$search(String text) {
		MenuHost host = backrooms$host;
		if (host == null) return;
		String q = text.toLowerCase(Locale.ROOT).trim();
		if (q.isEmpty()) {
			if (host.menu.isShowing(backrooms$results)) host.menu.closeAll();
			return;
		}
		List<GameRule<?>> hits = new ArrayList<>();
		for (GameRule<?> r : backrooms$all) {
			Component desc = Component.translatable(r.getDescriptionId() + ".description");
			if (r.id().toLowerCase(Locale.ROOT).contains(q) || Component.translatable(r.getDescriptionId()).getString().toLowerCase(Locale.ROOT).contains(q)
					|| r.category().label().getString().toLowerCase(Locale.ROOT).contains(q)
					|| ComponentUtils.isTranslationResolvable(desc) && desc.getString().toLowerCase(Locale.ROOT).contains(q)) {
				hits.add(r);
			}
		}
		backrooms$fill(backrooms$results, hits);
		if (!host.menu.isShowing(backrooms$results)) {
			host.menu.closeAll();
			host.menu.activate(host.menu.rootItem(0));
		} else {
			host.menu.refresh(backrooms$results);
		}
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void backrooms$init(CallbackInfo ci) {
		if (backrooms$host == null && ruleList != null) backrooms$build();
		if (backrooms$host != null) backrooms$host.layout(width, height);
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
		// in a world the rules arrive from the server after the screen opens
		if (backrooms$host == null && ruleList != null) backrooms$build();
		if (backrooms$host != null) backrooms$host.extract(g, font);
		else g.text(font, title, MenuHost.left(width), Math.round(height * 150 / 360f) - 22, MID, true);
	}

	@Override
	public void mouseMoved(double x, double y) {
		if (backrooms$host != null) backrooms$host.mouseMoved(font, x, y);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return backrooms$host != null && backrooms$host.mouseClicked(font, event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return backrooms$host != null && backrooms$host.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return backrooms$host != null && backrooms$host.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return backrooms$host != null && backrooms$host.mouseScrolled(font, x, y, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (backrooms$host == null) {
			if (event.isEscape()) onClose();
			return event.isEscape();
		}
		return backrooms$host.keyPressed(event, this::onClose);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		MenuHost host = backrooms$host;
		if (host == null) return false;
		// typing anywhere searches
		if (!host.menu.isEditing() && backrooms$searchItem != null && event.isAllowedChatCharacter() && event.codepoint() != ' ') {
			host.menu.closeAll();
			host.menu.edit(backrooms$searchItem);
			backrooms$search.moveCursorToEnd(false);
		}
		return host.charTyped(event);
	}
}
