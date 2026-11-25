package com.akf.garden.client;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.VarietyCondition;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.appearance.VarietyPattern;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.item.FlowerText;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.network.SyncedRegistry;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.state.PlayerAlmanac;
import com.akf.garden.state.RegistryState;
import com.akf.garden.strain.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 図鑑の画面（設計書 6.4）。サーバーから届いた図鑑（{@link PlayerAlmanac}）と名前付き品種・登録品種の名簿を見せるだけ。
 * タブ：品種（色の一覧表）・名前付き・記録・家系図・登録品種。「品種登録」で名前を入れる画面を開く。
 */
public class AlmanacScreen extends Screen {
	private static final int W = 300, H = 214;
	private static final int LINE_H = 11;
	private static final int CONTENT_Y = 28, CONTENT_H = 154;
	private static final int CELL_W = 34, CELL_H = 10, LABEL_W = 60;
	private static final int TEXT = 0xFF3A2A18, DIM = 0xFF7A6A58, GOLD = 0xFF9A6A00, PAPER = 0xFFF3E9D2, EDGE = 0xFF6B4A2B;

	private enum Tab {
		VARIETIES, NAMED, RECORDS, FAMILY, REGISTRY
	}

	/** 1行：文字、字下げ、色。{@code colorName} があれば、色の一覧表の1行（{@code strain} の系統）。 */
	private record Line(Component text, int indent, int color, String strain, String colorName) {
		Line(Component text, int indent, int color) {
			this(text, indent, color, null, null);
		}
	}

	private final PlayerAlmanac almanac;
	private Tab tab = Tab.VARIETIES;
	private final List<Line> lines = new ArrayList<>();
	private int scroll;
	private Button registerButton;

	public AlmanacScreen(PlayerAlmanac almanac) {
		super(Component.translatable("screen.ak_garden.almanac.title"));
		this.almanac = almanac;
	}

	private int left() {
		return (width - W) / 2;
	}

	private int top() {
		return (height - H) / 2;
	}

	@Override
	protected void init() {
		Tab[] tabs = Tab.values();
		int tw = (W - 16) / tabs.length;
		for (int i = 0; i < tabs.length; i++) {
			Tab t = tabs[i];
			addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.almanac.tab." + t.name().toLowerCase(Locale.ROOT)), b -> {
				tab = t;
				scroll = 0;
				rebuild();
			}).bounds(left() + 8 + i * tw, top() + 6, tw - 2, 16).build());
		}
		registerButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.almanac.register"),
				b -> minecraft.gui.setScreen(new RegisterVarietyScreen(this))).bounds(left() + 8, top() + H - 24, 110, 16).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left() + W - 78, top() + H - 24, 70, 16).build());
		rebuild();
	}

	@Override
	public void tick() {
		if (registerButton == null || minecraft == null || minecraft.player == null) return;
		ItemStack held = minecraft.player.getMainHandItem();
		GenomeData genome = held.get(ModDataComponents.GENOME);
		registerButton.active = held.getItem() instanceof GenomeItem && genome != null && !genome.isRegistered();
	}

	// ---- 中身の行

	private void rebuild() {
		lines.clear();
		switch (tab) {
			case VARIETIES -> varieties();
			case NAMED -> named();
			case RECORDS -> records();
			case FAMILY -> family();
			case REGISTRY -> registry();
		}
	}

	private void add(Component text, int indent, int color) {
		lines.add(new Line(text, indent, color));
	}

	private void varieties() {
		for (Strain strain : ModStrains.all()) {
			long found = almanac.varieties().keySet().stream().filter(k -> k.startsWith(strain.id() + "/")).count();
			add(Component.translatable("screen.ak_garden.almanac.strain", Component.translatable(strain.translationKey()), found), 0, TEXT);
			for (String color : ColorMap.DEFAULT.colors()) lines.add(new Line(Component.translatable("flower.ak_garden.color." + color), 4, TEXT, strain.id(), color));
		}
		add(Component.translatable("screen.ak_garden.almanac.grid_help"), 0, DIM);
	}

	private void named() {
		int found = almanac.named().size();
		add(Component.translatable("screen.ak_garden.almanac.named_count", found, NamedVarieties.all().size()), 0, TEXT);
		int hints = VarietyPattern.hintCount(found);
		for (Strain strain : ModStrains.all()) {
			for (NamedVarieties.Named n : NamedVarieties.ofStrain(strain.id())) {
				Integer day = almanac.named().get(n.id().toString());
				if (day != null) {
					add(Component.translatable("screen.ak_garden.almanac.named_found", n.name(), day), 0, GOLD);
					add(withCondition(parts(n.pattern().hint(VarietyPattern.PARTS)), n.condition()), 10, DIM);
				} else {
					add(withCondition(Component.translatable("screen.ak_garden.almanac.named_unknown", parts(n.pattern().hint(hints))), n.condition()), 0, DIM);
				}
			}
		}
	}

	private void records() {
		add(Component.translatable("screen.ak_garden.almanac.record.varieties", almanac.varieties().size()), 0, TEXT);
		add(Component.translatable("screen.ak_garden.almanac.record.named", almanac.named().size(), NamedVarieties.all().size()), 0, TEXT);
		add(Component.translatable("screen.ak_garden.almanac.record.longest", almanac.longestGeneration()), 0, TEXT);
		MutableComponent rare = Component.empty();
		boolean first = true;
		for (String r : almanac.rare()) {
			if (!first) rare.append(Component.translatable("flower.ak_garden.separator"));
			first = false;
			rare.append(Component.translatable("flower.ak_garden.special." + r));
		}
		add(Component.translatable("screen.ak_garden.almanac.record.rare", first ? Component.translatable("screen.ak_garden.almanac.none") : rare), 0, TEXT);
		add(Component.translatable("screen.ak_garden.almanac.record.land"), 0, TEXT);
		if (almanac.land().isEmpty()) add(Component.translatable("screen.ak_garden.almanac.none"), 10, DIM);
		for (Map.Entry<String, Integer> e : almanac.land().entrySet()) {
			add(Component.translatable("screen.ak_garden.almanac.dated", FlowerText.landVariety(e.getKey()), e.getValue()), 10, TEXT);
		}
		add(Component.translatable("screen.ak_garden.almanac.record.sports"), 0, TEXT);
		if (almanac.sports().isEmpty()) add(Component.translatable("screen.ak_garden.almanac.none"), 10, DIM);
		for (PlayerAlmanac.Dated s : almanac.sports()) {
			add(Component.translatable("screen.ak_garden.almanac.dated", describe(s.id()), s.day()), 10, TEXT);
		}
	}

	private void family() {
		if (almanac.inspected().isEmpty()) {
			add(Component.translatable("screen.ak_garden.almanac.family_empty"), 0, DIM);
			return;
		}
		for (PlayerAlmanac.Inspected r : almanac.inspected()) {
			GenomeData g = r.genome();
			VarietyKey key = VarietyKey.of(r.strain(), Phenotype.of(g.genome()), ColorMap.DEFAULT);
			MutableComponent head = Component.translatable("screen.ak_garden.almanac.dated", FlowerText.describe(key), r.day());
			NamedVarieties.Named named = NamedVarieties.nameFor(key);
			if (named != null) head.append(" ").append(named.name());
			MutableComponent registered = SyncedRegistry.label(g.registered());
			if (registered != null) head.append(" ").append(registered);
			add(head, 0, GOLD);
			Ancestors a = g.ancestors();
			if (a.isEmpty()) add(Component.translatable("screen.ak_garden.almanac.family.wild"), 10, TEXT);
			ancestor("father", a.father(), 10);
			ancestor("mother", a.mother(), 10);
			ancestor("father_father", a.fatherFather(), 20);
			ancestor("father_mother", a.fatherMother(), 20);
			ancestor("mother_father", a.motherFather(), 20);
			ancestor("mother_mother", a.motherMother(), 20);
			if (g.hiddenGenerations() > 0) add(Component.translatable("screen.ak_garden.almanac.family.hidden", g.hiddenGenerations()), 10, DIM);
			add(Component.translatable("screen.ak_garden.almanac.family.info", g.visibleGeneration(), g.totalGeneration(), g.inbreeding()), 10, DIM);
			add(Component.translatable("screen.ak_garden.almanac.family.lineage", FlowerText.lineage(g.lineage())), 10, DIM);
		}
	}

	private void ancestor(String role, Ancestor a, int indent) {
		if (a == null) return;
		MutableComponent text = Component.translatable("screen.ak_garden.almanac.family." + role, describe(a.variety()));
		if (a.sport()) text.append(" ").append(Component.translatable("tooltip.ak_garden.sport").withStyle(ChatFormatting.LIGHT_PURPLE));
		add(text, indent, TEXT);
	}

	private void registry() {
		Map<Integer, RegistryState.Entry> all = SyncedRegistry.all();
		if (all.isEmpty()) {
			add(Component.translatable("screen.ak_garden.almanac.registry_empty"), 0, DIM);
			return;
		}
		DateTimeFormatter date = DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneId.systemDefault());
		for (RegistryState.Entry e : all.values()) {
			MutableComponent head = Component.translatable("screen.ak_garden.almanac.registry_line", e.id(), e.name(), e.creatorName(),
					date.format(Instant.ofEpochMilli(e.registeredAt())));
			if (almanac.grownRegistered().contains(e.id())) head.append(" ").append(Component.translatable("screen.ak_garden.almanac.grown"));
			add(head, 0, GOLD);
			add(describe(e.variety()), 10, DIM);
		}
	}

	/** 特別な条件があれば「（満月の夜に咲く）」を後ろに足す（設計書 4.4.3）。 */
	private static Component withCondition(Component text, VarietyCondition c) {
		if (c.isEmpty()) return text;
		MutableComponent parts = Component.empty();
		boolean first = true;
		List<Component> items = new ArrayList<>();
		if (c.time() != null) items.add(Component.translatable("condition.ak_garden." + c.time()));
		if (c.fullMoon()) items.add(Component.translatable("condition.ak_garden.full_moon"));
		if (c.rain()) items.add(Component.translatable("condition.ak_garden.rain"));
		if (c.snowy()) items.add(Component.translatable("condition.ak_garden.snowy"));
		if (c.greenhouse()) items.add(Component.translatable("condition.ak_garden.greenhouse"));
		if (c.biome() != null) items.add(Component.translatable("condition.ak_garden.biome", FlowerText.biome(c.biome())));
		for (Component item : items) {
			if (!first) parts.append(Component.translatable("flower.ak_garden.separator"));
			first = false;
			parts.append(item);
		}
		return text.copy().append(" ").append(Component.translatable("condition.ak_garden.wrap", parts).withStyle(ChatFormatting.DARK_AQUA));
	}

	/** 見た目のキーの文字を「橙・濃い・八重・大輪」に。読めなければそのまま。 */
	private static Component describe(String variety) {
		VarietyKey key = VarietyKey.parse(variety);
		return key == null ? Component.literal(variety) : FlowerText.describe(key);
	}

	/** 名前付き品種の見た目の型の部分（ヒント）を「橙・八重」に。 */
	private static Component parts(List<VarietyPattern.Hint> hint) {
		if (hint.isEmpty()) return Component.literal("?");
		MutableComponent text = Component.empty();
		boolean first = true;
		for (VarietyPattern.Hint h : hint) {
			if (!first) text.append(Component.translatable("flower.ak_garden.separator"));
			first = false;
			String kind = switch (h.part()) {
				case VarietyPattern.COLOR -> "color";
				case VarietyPattern.DEPTH -> "depth";
				case VarietyPattern.FORM -> "form";
				case VarietyPattern.SIZE -> "size";
				case VarietyPattern.PATTERN -> "pattern";
				default -> "special";
			};
			text.append(Component.translatable("flower.ak_garden." + kind + "." + h.value()));
		}
		return text;
	}

	// ---- 描く

	private int visibleLines() {
		return CONTENT_H / LINE_H;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		int max = Math.max(0, lines.size() - visibleLines());
		scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(scrollY)));
		return true;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		int x = left(), y = top();
		g.fill(x - 1, y - 1, x + W + 1, y + H + 1, EDGE);
		g.fill(x, y, x + W, y + H, PAPER);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		int x = left(), y = top();
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		int cy = y + CONTENT_Y;
		int shown = visibleLines();
		List<Component> tooltip = null;
		for (int i = 0; i < shown && scroll + i < lines.size(); i++) {
			Line line = lines.get(scroll + i);
			int ly = cy + i * LINE_H;
			int lx = x + 10 + line.indent();
			if (line.colorName() != null) {
				g.text(font, line.text(), lx, ly + 1, TEXT, false);
				for (Depth depth : Depth.values()) {
					int cx = x + 10 + LABEL_W + depth.ordinal() * (CELL_W + 4);
					List<String> found = found(line.strain(), line.colorName(), depth);
					int fill = found.isEmpty() ? 0xFFCFC4AE : 0xFF000000 | ColorMap.DEFAULT.rgb(line.colorName(), depth);
					g.fill(cx - 1, ly - 1, cx + CELL_W + 1, ly + CELL_H + 1, EDGE);
					g.fill(cx, ly, cx + CELL_W, ly + CELL_H, fill);
					if (!found.isEmpty()) g.text(font, Integer.toString(found.size()), cx + 2, ly + 1, 0xFF202020, false);
					if (mouseX >= cx && mouseX < cx + CELL_W && mouseY >= ly && mouseY < ly + CELL_H) tooltip = cellTooltip(line, depth, found);
				}
			} else {
				List<FormattedCharSequence> wrapped = font.split(line.text(), W - 20 - line.indent());
				g.text(font, wrapped.isEmpty() ? FormattedCharSequence.EMPTY : wrapped.getFirst(), lx, ly + 1, line.color(), false);
			}
		}
		if (lines.size() > shown) {
			g.text(font, (scroll + 1) + "-" + Math.min(lines.size(), scroll + shown) + " / " + lines.size(), x + 124, y + H - 20, DIM, false);
		}
		if (tab == Tab.VARIETIES) {
			for (Depth depth : Depth.values()) {
				g.text(font, Component.translatable("flower.ak_garden.depth." + depth.id()), x + 10 + LABEL_W + depth.ordinal() * (CELL_W + 4),
						y + CONTENT_Y - 10, DIM, false);
			}
		}
		if (tooltip != null) g.setTooltipForNextFrame(font, tooltip.stream().map(Component::getVisualOrderText).toList(), mouseX, mouseY);
	}

	/** その色・濃さで見つけた見た目の品種のキー。 */
	private List<String> found(String strain, String color, Depth depth) {
		String prefix = strain + "/" + color + "/" + depth.id() + "/";
		List<String> out = new ArrayList<>();
		for (String k : almanac.varieties().keySet()) if (k.startsWith(prefix)) out.add(k);
		return out;
	}

	private List<Component> cellTooltip(Line line, Depth depth, List<String> found) {
		List<Component> out = new ArrayList<>();
		out.add(Component.translatable("flower.ak_garden.color." + line.colorName()).append(Component.translatable("flower.ak_garden.separator"))
				.append(Component.translatable("flower.ak_garden.depth." + depth.id())));
		if (found.isEmpty()) out.add(Component.translatable("screen.ak_garden.almanac.not_found").withStyle(ChatFormatting.GRAY));
		int n = 0;
		for (String k : found) {
			if (n++ >= 12) {
				out.add(Component.literal("…").withStyle(ChatFormatting.GRAY));
				break;
			}
			PlayerAlmanac.VarietyRecord r = almanac.varieties().get(k);
			out.add(Component.translatable("screen.ak_garden.almanac.cell_line", describe(k), r.count(), r.firstDay()).withStyle(ChatFormatting.GRAY));
		}
		return out;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
