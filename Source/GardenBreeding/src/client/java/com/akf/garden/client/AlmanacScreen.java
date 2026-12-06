package com.akf.garden.client;

import com.akf.garden.almanac.AlmanacRewards;
import com.akf.garden.breeding.GardenRules;
import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.VarietyCondition;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.appearance.VarietyPattern;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.data.GardenColors;
import com.akf.garden.data.NamedVarieties;
import com.akf.garden.item.FlowerText;
import com.akf.garden.item.GenomeItem;
import com.akf.garden.network.AlmanacS2C;
import com.akf.garden.network.ClaimRewardsC2S;
import com.akf.garden.network.SyncedRegistry;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.state.PlayerAlmanac;
import com.akf.garden.state.RegistryState;
import com.akf.garden.strain.Strain;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.lwjgl.sdl.SDLMouse;

/**
 * 図鑑の画面（設計書 6.4）。サーバーから届いた図鑑（{@link PlayerAlmanac}）と名前付き品種・登録品種の名簿を見せるだけ。
 * タブ：品種（色の一覧表）・名前付き・記録（いちばん上に次のめあて）・日記・家系図・登録品種。「品種登録」で名前を入れる画面を開く。
 * 届いた図鑑のごほうびがある時は「ごほうびを受け取る」を出す。押せるのは書見台の図鑑から開いた時だけ（設計書 6.5）。
 * どのタブも、いちばん上にそのタブの説明を出す。長い行は折り返す。画面が低い時は図鑑を低くして、1ページの行数を減らす。
 */
public class AlmanacScreen extends Screen {
	/** 幅。6つのタブの英語の文字（Varieties など）がボタンに入るように 312（いちばん狭い GUI の幅 320 に入る）。 */
	private static final int W = 312, MAX_H = 214, MIN_H = 130;
	private static final int LINE_H = 11, WRAP_INDENT = 6;
	/** 中身の始まり（タブのボタンは 6〜22、濃さの見出しは 27）と、下のボタンの分の高さ。 */
	private static final int CONTENT_Y = 38, HEADER_Y = 27, BOTTOM = 30;
	private static final int CELL_W = 34, CELL_H = 10, LABEL_W = 60;
	private static final int TEXT = 0xFF3A2A18, DIM = 0xFF7A6A58, GOLD = 0xFF9A6A00, PAPER = 0xFFF3E9D2, EDGE = 0xFF6B4A2B, RULE = 0xFFD8CBB0;
	/** スクロールバーの幅・右の端からの間、溝とつまみの色。 */
	private static final int BAR_W = 4, BAR_RIGHT = 6, BAR_HIT = 4, TRACK = 0xFFDDD0B6, THUMB = 0xFFA08660;

	private enum Tab {
		VARIETIES, NAMED, RECORDS, DIARY, FAMILY, REGISTRY
	}

	/**
	 * 1行：文字（折り返したあと）、字下げ、色。{@code colorName} があれば、色の一覧表の1行（{@code strain} の系統、左の文字は {@code label}）。
	 * {@code icon} があれば、その行と次の行の左に絵を描く（名前付き品種の絵、設計書 6.4）。
	 */
	private record Line(FormattedCharSequence text, int indent, int color, Component label, String strain, String colorName, ItemStack icon) {
		Line withIcon(ItemStack stack) {
			return new Line(text, indent, color, label, strain, colorName, stack);
		}
	}

	/** 名前付き品種の絵の字下げと、絵の右の文字の字下げ。 */
	private static final int ICON_INDENT = 4, ICON_TEXT_INDENT = 24;

	private final PlayerAlmanac almanac;
	/** 次のめあて（サーバーで選んだもの、設計書 6.6）。 */
	private final AlmanacS2C.NextGoalView nextGoal;
	/** 書見台に乗せた図鑑から開いたか（図鑑のごほうびを受け取れるか）。 */
	private final boolean atLectern;
	private Tab tab = Tab.VARIETIES;
	private final List<Line> lines = new ArrayList<>();
	private int scroll;
	private Button registerButton;
	private boolean registerTipSet;
	private Button claimButton;
	/** スクロールバーのつまみを引いている間と、つまみの上の端から押した所までの高さ。 */
	private boolean dragging;
	private double dragOffset;
	/** 前のフレームで左ボタンが押されていたか（ボタンの様子を毎フレーム読む時の、押した瞬間の見分け）。 */
	private boolean leftWasDown = true;

	public AlmanacScreen(PlayerAlmanac almanac, AlmanacS2C.NextGoalView nextGoal, boolean atLectern) {
		super(Component.translatable("screen.ak_garden.almanac.title"));
		this.almanac = almanac;
		this.nextGoal = nextGoal;
		this.atLectern = atLectern;
	}

	/** 届いた図鑑から画面を作る。図鑑の画面を開いている時（ごほうびを受け取って送り直された時）は、同じタブ・同じスクロールで開き直す。 */
	public static AlmanacScreen of(AlmanacS2C payload, Screen current) {
		AlmanacScreen screen = new AlmanacScreen(payload.almanac(), payload.nextGoal(), payload.atLectern());
		if (current instanceof AlmanacScreen previous) {
			screen.tab = previous.tab;
			screen.scroll = previous.scroll;
		}
		return screen;
	}

	private int left() {
		return (width - W) / 2;
	}

	/** 図鑑の高さ。画面が低い時は低くする。 */
	private int h() {
		return Math.max(MIN_H, Math.min(MAX_H, height - 8));
	}

	private int top() {
		return Math.max(0, (height - h()) / 2);
	}

	@Override
	protected void init() {
		Tab[] tabs = Tab.values();
		// タブは左右の余白を詰めて真ん中に寄せる（ボタンの文字は左右に 2 ずつ空くので、文字に使えるのは幅 - 4）
		int tw = (W - 12) / tabs.length;
		int tabLeft = left() + (W - (tabs.length * tw - 2)) / 2;
		for (int i = 0; i < tabs.length; i++) {
			Tab t = tabs[i];
			addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.almanac.tab." + t.name().toLowerCase(Locale.ROOT)), b -> {
				tab = t;
				scroll = 0;
				rebuild();
			}).bounds(tabLeft + i * tw, top() + 6, tw - 2, 16).build());
		}
		registerButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.almanac.register"),
				b -> minecraft.gui.setScreen(new RegisterVarietyScreen(this))).bounds(left() + 8, top() + h() - 24, 110, 16).build());
		claimButton = addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.almanac.claim"), b -> {
			b.active = false;
			ClientPlayNetworking.send(ClaimRewardsC2S.INSTANCE);
		}).bounds(left() + 122, top() + h() - 24, 96, 16).build());
		claimButton.visible = AlmanacRewards.hasReady(almanac);
		claimButton.active = atLectern;
		claimButton.setTooltip(Tooltip.create(Component.translatable(
				atLectern ? "screen.ak_garden.almanac.claim_ready" : "screen.ak_garden.almanac.claim_hint")));
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left() + W - 78, top() + h() - 24, 70, 16).build());
		rebuild();
		registerTipSet = false;
		tick();
	}

	@Override
	public void tick() {
		if (registerButton == null || minecraft == null || minecraft.player == null) return;
		ItemStack held = minecraft.player.getMainHandItem();
		GenomeData genome = held.get(ModDataComponents.GENOME);
		boolean can = held.getItem() instanceof GenomeItem && genome != null && !genome.isRegistered();
		if (can != registerButton.active || !registerTipSet) {
			registerTipSet = true;
			registerButton.active = can;
			registerButton.setTooltip(Tooltip.create(Component.translatable(
					can ? "screen.ak_garden.almanac.register_ready" : "screen.ak_garden.almanac.register_hint")));
		}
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
			case DIARY -> diary();
		}
		scroll = Math.max(0, Math.min(maxScroll(), scroll));
	}

	/** 行の頭に来てはいけない文字（行頭の禁則）。 */
	static final String NO_LINE_START = "、。，．・：；？！）」』】〕〉》,.:;!?)]";
	/** 行の頭が禁則の文字になった時に、折り返す幅を狭めてやり直す回数の上限（1回 1 ピクセル）。 */
	private static final int KINSOKU_TRIES = 24;

	/** 1行を足す。幅に入らなければ折り返す（続きの行は少し下げる。行の頭に「、」「。」などが来ないようにする）。 */
	private void add(Component text, int indent, int color) {
		int width = W - 20 - BAR_W - BAR_RIGHT - indent - WRAP_INDENT;
		List<FormattedCharSequence> wrapped = font.split(text, width);
		for (int t = 1; t <= KINSOKU_TRIES && startsBadly(wrapped); t++) {
			List<FormattedCharSequence> narrower = font.split(text, width - t);
			if (!startsBadly(narrower)) {
				wrapped = narrower;
				break;
			}
		}
		if (wrapped.isEmpty()) {
			blank();
			return;
		}
		for (int i = 0; i < wrapped.size(); i++) {
			lines.add(new Line(wrapped.get(i), i == 0 ? indent : indent + WRAP_INDENT, color, null, null, null, null));
		}
	}

	/** 2行目から後のどれかの行の頭が、禁則の文字か。 */
	private static boolean startsBadly(List<FormattedCharSequence> wrapped) {
		for (int i = 1; i < wrapped.size(); i++) {
			int c = firstChar(wrapped.get(i));
			if (c >= 0 && NO_LINE_START.indexOf(c) >= 0) return true;
		}
		return false;
	}

	/** 行のいちばん初めの文字（空なら -1）。 */
	static int firstChar(FormattedCharSequence line) {
		int[] first = {-1};
		line.accept((index, style, codePoint) -> {
			first[0] = codePoint;
			return false;
		});
		return first[0];
	}

	private void blank() {
		lines.add(new Line(FormattedCharSequence.EMPTY, 0, TEXT, null, null, null, null));
	}

	/** タブのいちばん上の説明と、そのあとの1行あけ。 */
	private void help(String tabName) {
		add(Component.translatable("screen.ak_garden.almanac.help." + tabName), 0, DIM);
		blank();
	}

	private void varieties() {
		help("varieties");
		int cells = 0;
		for (String ignored : GardenColors.get().colors()) cells += Depth.values().length;
		boolean first = true;
		for (Strain strain : ModStrains.all()) {
			if (!first) blank();
			first = false;
			String prefix = strain.id() + "/";
			long found = almanac.varieties().keySet().stream().filter(k -> k.startsWith(prefix)).count();
			int colors = 0;
			for (String color : GardenColors.get().colors()) {
				for (Depth depth : Depth.values()) if (!found(strain.id(), color, depth).isEmpty()) colors++;
			}
			add(Component.translatable("screen.ak_garden.almanac.strain", Component.translatable(strain.translationKey()), colors, cells, found), 0, GOLD);
			for (String color : GardenColors.get().colors()) {
				lines.add(new Line(FormattedCharSequence.EMPTY, 4, TEXT, FlowerText.color(color), strain.id(), color, null));
			}
		}
	}

	private void named() {
		help("named");
		int found = almanac.named().size();
		add(Component.translatable("screen.ak_garden.almanac.named_count", found, NamedVarieties.all().size()), 0, TEXT);
		int hints = VarietyPattern.hintCount(found);
		for (Strain strain : ModStrains.all()) {
			List<NamedVarieties.Named> ofStrain = NamedVarieties.ofStrain(strain.id());
			if (ofStrain.isEmpty()) continue;
			long foundHere = ofStrain.stream().filter(n -> almanac.named().containsKey(n.id().toString())).count();
			blank();
			add(Component.translatable("screen.ak_garden.almanac.named_strain", Component.translatable(strain.translationKey()), foundHere, ofStrain.size()), 0, GOLD);
			for (NamedVarieties.Named n : ofStrain) {
				PlayerAlmanac.NamedRecord record = almanac.named().get(n.id().toString());
				if (record != null) {
					// 絵は記録した見た目のキーの切り花で描く（古い記録は条件の * を埋めた見た目、設計書 6.4）
					int first = lines.size();
					add(Component.translatable("screen.ak_garden.almanac.named_found", n.name(), record.day()), ICON_TEXT_INDENT, TEXT);
					lines.set(first, lines.get(first).withIcon(namedIcon(n, record)));
					add(withCondition(parts(n.pattern().hint(VarietyPattern.PARTS)), n), ICON_TEXT_INDENT, DIM);
					record.where().ifPresent(where -> add(Component.translatable("screen.ak_garden.almanac.named_where",
							dimensionName(where), where.pos().getX(), where.pos().getY(), where.pos().getZ()), ICON_TEXT_INDENT, DIM));
				} else {
					add(withCondition(Component.translatable("screen.ak_garden.almanac.named_unknown", parts(n.pattern().hint(hints))), n), 4, DIM);
				}
			}
		}
	}

	/** 名前付き品種の絵：記録した見た目のキーを持たせた切り花。 */
	private static ItemStack namedIcon(NamedVarieties.Named n, PlayerAlmanac.NamedRecord record) {
		String key = record.variety();
		if (key.isEmpty()) key = n.pattern().example(GardenColors.get().colors().iterator().next()).toString();
		ItemStack stack = new ItemStack(ModItems.CUT_FLOWER);
		stack.set(ModDataComponents.VARIETY, key);
		return stack;
	}

	/** ディメンションの名前（言語ファイルに無ければ ID のまま）。 */
	private static Component dimensionName(GlobalPos where) {
		Identifier id = where.dimension().identifier();
		return Component.translatableWithFallback("screen.ak_garden.almanac.dimension." + id.getNamespace() + "." + id.getPath(), id.toString());
	}

	private void records() {
		help("records");
		nextGoal();
		blank();
		int known = almanac.varieties().size();
		add(Component.translatable("screen.ak_garden.almanac.record.rewards"), 0, GOLD);
		for (AlmanacRewards.Goal goal : AlmanacRewards.goals()) {
			int have = goal.named() ? almanac.named().size() : known;
			Component need = Component.translatable("screen.ak_garden.almanac.reward_need." + (goal.named() ? "named" : "varieties"), goal.count());
			Component what = Component.translatable("message.ak_garden.reward." + goal.id());
			if (almanac.progress().contains(goal.flag())) {
				add(Component.translatable("screen.ak_garden.almanac.reward_done", need, what), 10, DIM);
			} else if (almanac.progress().contains(goal.readyFlag()) || have >= goal.count()) {
				add(Component.translatable("screen.ak_garden.almanac.reward_ready", need, what), 10, GOLD);
			} else {
				add(Component.translatable("screen.ak_garden.almanac.reward_todo", need, what, goal.count() - have), 10, TEXT);
			}
		}
		add(Component.translatable("screen.ak_garden.almanac.record.magnifier"), 0, GOLD);
		if (known < GardenRules.MAGNIFIER_MARKS_AT) {
			add(Component.translatable("screen.ak_garden.almanac.magnifier.marks", GardenRules.MAGNIFIER_MARKS_AT - known), 10, TEXT);
		}
		if (known < GardenRules.MAGNIFIER_GENES_AT) {
			add(Component.translatable("screen.ak_garden.almanac.magnifier.genes", GardenRules.MAGNIFIER_GENES_AT - known), 10, TEXT);
		} else {
			add(Component.translatable("screen.ak_garden.almanac.magnifier.all"), 10, DIM);
		}
		blank();
		add(Component.translatable("screen.ak_garden.almanac.record.varieties", known), 0, TEXT);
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

	/** 次のめあて（設計書 6.6）：「？」と、名前付きのタブと同じヒントと条件、手がかり（よく合った見つけた品種と、合う部分の数）。 */
	private void nextGoal() {
		add(Component.translatable("screen.ak_garden.almanac.next_goal"), 0, GOLD);
		switch (nextGoal.kind()) {
			case AlmanacS2C.NextGoalView.START -> add(Component.translatable("screen.ak_garden.almanac.next_goal.start"), 10, TEXT);
			case AlmanacS2C.NextGoalView.ALL_FOUND -> add(Component.translatable("screen.ak_garden.almanac.next_goal.all"), 10, TEXT);
			default -> {
				NamedVarieties.Named n = NamedVarieties.byId(net.minecraft.resources.Identifier.tryParse(nextGoal.named()));
				if (n == null) {
					add(Component.translatable("screen.ak_garden.almanac.next_goal.all"), 10, DIM);
					return;
				}
				int hints = VarietyPattern.hintCount(almanac.named().size());
				add(withCondition(Component.translatable("screen.ak_garden.almanac.named_unknown", parts(n.pattern().hint(hints))), n), 10, TEXT);
				if (!nextGoal.clue().isEmpty()) {
					add(Component.translatable("screen.ak_garden.almanac.next_goal.clue", describe(nextGoal.clue()), nextGoal.matched(), nextGoal.total()),
							10, DIM);
				} else {
					add(Component.translatable("screen.ak_garden.almanac.next_goal.no_clue"), 10, DIM);
				}
			}
		}
	}

	/** 庭の日記（設計書 6.7）：新しい順。文は種類ごとに言語ファイルから作る。 */
	private void diary() {
		help("diary");
		if (almanac.diary().isEmpty()) {
			add(Component.translatable("screen.ak_garden.almanac.diary_empty"), 0, DIM);
			return;
		}
		for (PlayerAlmanac.DiaryEntry e : almanac.diary()) {
			add(Component.translatable("screen.ak_garden.almanac.diary.day", e.day(), diaryText(e, almanac)), 0, TEXT);
		}
	}

	private static Component diaryText(PlayerAlmanac.DiaryEntry e, PlayerAlmanac almanac) {
		List<String> a = e.args();
		String first = a.isEmpty() ? "" : a.getFirst();
		String key = "screen.ak_garden.almanac.diary." + e.kind();
		return switch (e.kind()) {
			case "start", "first_bloom" -> Component.translatable(key, strainName(first));
			case "named" -> {
				NamedVarieties.Named n = NamedVarieties.byId(net.minecraft.resources.Identifier.tryParse(first));
				Component name = n == null ? Component.literal(first) : n.name();
				// 咲いた所が記録にあれば座標も付ける（設計書 6.7）
				PlayerAlmanac.NamedRecord record = almanac.named().get(first);
				if (record != null && record.where().isPresent()) {
					BlockPos p = record.where().get().pos();
					yield Component.translatable(key + "_at", name, p.getX(), p.getY(), p.getZ());
				}
				yield Component.translatable(key, name);
			}
			case "sport" -> Component.translatable(key, describe(first));
			case "rare" -> Component.translatable(key, Component.translatable("flower.ak_garden.special." + first));
			case "generation", "register" -> Component.translatable(key, first);
			case "land" -> Component.translatable(key, FlowerText.landVariety(first));
			case "reward" -> Component.translatable(key, Component.translatable("message.ak_garden.reward." + first));
			case "show" -> Component.translatable(key, Component.translatable("show.ak_garden.division." + first),
					Component.translatable("show.ak_garden.ribbon." + (a.size() > 1 ? a.get(1) : "")));
			default -> Component.translatable(key);
		};
	}

	private static Component strainName(String id) {
		Strain s = ModStrains.byId(id);
		return s == null ? Component.literal(id) : Component.translatable(s.translationKey());
	}

	private void family() {
		if (almanac.inspected().isEmpty()) {
			add(Component.translatable("screen.ak_garden.almanac.family_empty"), 0, DIM);
			return;
		}
		help("family");
		boolean first = true;
		for (PlayerAlmanac.Inspected r : almanac.inspected()) {
			if (!first) blank();
			first = false;
			GenomeData g = r.genome();
			VarietyKey key = VarietyKey.of(r.strain(), Phenotype.of(g.genome()), GardenColors.get());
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
		help("registry");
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

	/** 育ての条件があれば「［2種類の花の血・5世代目から］」を、特別な条件があれば「（満月の夜に咲く）」を後ろに足す（設計書 4.4.3）。 */
	private static Component withCondition(Component text, NamedVarieties.Named n) {
		MutableComponent out = text.copy();
		if (!n.growth().isEmpty()) {
			out.append(" ").append(Component.translatable("condition.ak_garden.growth_wrap", FlowerText.growth(n.growth()))
					.withStyle(ChatFormatting.DARK_GREEN));
		}
		VarietyCondition c = n.condition();
		if (c.isEmpty()) return out;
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
		return out.append(" ").append(Component.translatable("condition.ak_garden.wrap", parts).withStyle(ChatFormatting.DARK_AQUA));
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

	/** 1ページの行数（図鑑の高さから決める）。 */
	private int visibleLines() {
		return Math.max(1, (h() - CONTENT_Y - BOTTOM) / LINE_H);
	}

	private int maxScroll() {
		return Math.max(0, lines.size() - visibleLines());
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(scrollY)));
		return true;
	}

	// ---- スクロールバー（1ページに入らない時だけ。右の端。つまみを引くか、溝を押すとそこへ動く）

	private int barX() {
		return left() + W - BAR_RIGHT - BAR_W;
	}

	private int barTop() {
		return top() + CONTENT_Y - 1;
	}

	private int barHeight() {
		return visibleLines() * LINE_H;
	}

	private int thumbHeight() {
		return Math.max(10, barHeight() * visibleLines() / Math.max(1, lines.size()));
	}

	private int thumbY() {
		int max = maxScroll();
		return barTop() + (max == 0 ? 0 : (barHeight() - thumbHeight()) * scroll / max);
	}

	/** 押せる所はバーより広く取る（中身の右の端から図鑑の右の端まで、上下も少し）。バーは細いので、ちょうどの所だと外れやすい。 */
	private boolean onBar(double mouseX, double mouseY) {
		return maxScroll() > 0 && mouseX >= barX() - BAR_HIT && mouseX < left() + W && mouseY >= barTop() - 2 && mouseY < barTop() + barHeight() + 2;
	}

	/** つまみの上の端が {@code thumbTop} になるように、スクロールの位置を決める。 */
	private void scrollToThumb(double thumbTop) {
		int room = barHeight() - thumbHeight();
		if (room <= 0) return;
		double t = (thumbTop - barTop()) / room;
		scroll = (int) Math.round(Math.max(0, Math.min(1, t)) * maxScroll());
	}

	/** バーを押した所から引き始める。つまみの上ならそのまま、溝ならつまみの真ん中がそこへ来るように動かす。 */
	private void startDrag(double mouseY) {
		int ty = thumbY();
		if (mouseY >= ty && mouseY < ty + thumbHeight()) {
			dragOffset = mouseY - ty;
		} else {
			dragOffset = thumbHeight() / 2.0;
			scrollToThumb(mouseY - dragOffset);
		}
		dragging = true;
	}

	/**
	 * 左ボタンの様子を毎フレーム SDL から直に読んで、つまみを動かす。ほかの Mod（マウスの操作を変える Mod など）が
	 * 画面へのクリック・引く・離すの知らせを途中で取ってしまっても、バーが動くようにする。
	 */
	private void pollBar(double mouseX, double mouseY) {
		boolean down = (SDLMouse.nSDL_GetMouseState(0L, 0L) & SDLMouse.SDL_BUTTON_LMASK) != 0;
		if (!down) {
			dragging = false;
		} else if (dragging) {
			scrollToThumb(mouseY - dragOffset);
		} else if (!leftWasDown && onBar(mouseX, mouseY)) {
			startDrag(mouseY);
		}
		leftWasDown = down;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0 && onBar(event.x(), event.y())) {
			if (!dragging) startDrag(event.y());
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging) {
			scrollToThumb(event.y() - dragOffset);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging && event.button() == 0) {
			dragging = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractBackground(g, mouseX, mouseY, partialTick);
		int x = left(), y = top(), h = h();
		g.fill(x - 1, y - 1, x + W + 1, y + h + 1, EDGE);
		g.fill(x, y, x + W, y + h, PAPER);
		g.fill(x + 6, y + CONTENT_Y - 3, x + W - 6, y + CONTENT_Y - 2, RULE);
		g.fill(x + 6, y + h - BOTTOM + 1, x + W - 6, y + h - BOTTOM + 2, RULE);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		int x = left(), y = top(), h = h();
		pollBar(mouseX, mouseY);
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		int cy = y + CONTENT_Y;
		int shown = visibleLines();
		List<Component> tooltip = null;
		for (int i = 0; i < shown && scroll + i < lines.size(); i++) {
			Line line = lines.get(scroll + i);
			int ly = cy + i * LINE_H;
			int lx = x + 10 + line.indent();
			if (line.colorName() != null) {
				g.text(font, line.label(), lx, ly + 1, TEXT, false);
				for (Depth depth : Depth.values()) {
					int cx = x + 10 + LABEL_W + depth.ordinal() * (CELL_W + 4);
					List<String> found = found(line.strain(), line.colorName(), depth);
					int fill = found.isEmpty() ? 0xFFCFC4AE : 0xFF000000 | GardenColors.get().rgb(line.colorName(), depth);
					g.fill(cx - 1, ly - 1, cx + CELL_W + 1, ly + CELL_H + 1, EDGE);
					g.fill(cx, ly, cx + CELL_W, ly + CELL_H, fill);
					if (!found.isEmpty()) g.text(font, Integer.toString(found.size()), cx + 2, ly + 1, 0xFF202020, false);
					if (mouseX >= cx && mouseX < cx + CELL_W && mouseY >= ly && mouseY < ly + CELL_H) tooltip = cellTooltip(line, depth, found);
				}
			} else {
				g.text(font, line.text(), lx, ly + 1, line.color(), false);
			}
			// 名前付き品種の絵は2行分の高さを使うので、次の行も見えている時だけ描く
			if (line.icon() != null && i + 1 < shown) {
				g.item(line.icon(), x + 10 + ICON_INDENT, ly + (2 * LINE_H - 16) / 2);
			}
		}
		if (lines.size() > shown) {
			// The line counter shares its place with the claim button: leave it out while the button is shown (the thumb still tells where we are)
			if (claimButton == null || !claimButton.visible) {
				g.text(font, (scroll + 1) + "-" + Math.min(lines.size(), scroll + shown) + " / " + lines.size(), x + 124, y + h - 20, DIM, false);
			}
			int bx = barX(), by = barTop(), ty = thumbY(), th = thumbHeight();
			boolean hot = dragging || onBar(mouseX, mouseY);
			g.fill(bx, by, bx + BAR_W, by + barHeight(), TRACK);
			g.fill(bx, ty, bx + BAR_W, ty + th, hot ? EDGE : THUMB);
		}
		if (tab == Tab.VARIETIES) {
			for (Depth depth : Depth.values()) {
				g.text(font, Component.translatable("flower.ak_garden.depth." + depth.id()), x + 10 + LABEL_W + depth.ordinal() * (CELL_W + 4),
						y + HEADER_Y, DIM, false);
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
		out.add(FlowerText.color(line.colorName()).append(Component.translatable("flower.ak_garden.separator"))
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
