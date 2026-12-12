package com.akf.garden.state;

import com.akf.garden.AkGarden;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 品評会（SavedData {@code ak_garden:show}、設計書 7.4・10章）：今の回とお題、看板、申し込み、まだ渡していない結果、前の回の結果、
 * トロフィーを渡した部門。
 */
public final class ShowState extends SavedData {
	/**
	 * 申し込み1つ。
	 *
	 * @param player   申し込んだ人
	 * @param name     名前（申し込んだ時のもの）
	 * @param division 部門（{@code single}・{@code garden}・{@code theme}）
	 * @param score    点数
	 * @param village  村の品評会の看板から申し込んだか（設計書 7.4.2）
	 */
	public record Entry(UUID player, String name, String division, int score, boolean village) {
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("player").forGetter(Entry::player),
				Codec.STRING.optionalFieldOf("name", "").forGetter(Entry::name),
				Codec.STRING.fieldOf("division").forGetter(Entry::division),
				Codec.INT.fieldOf("score").forGetter(Entry::score),
				Codec.BOOL.optionalFieldOf("village", false).forGetter(Entry::village)
		).apply(i, Entry::new));

		public Entry(UUID player, String name, String division, int score) {
			this(player, name, division, score, false);
		}
	}

	/**
	 * 結果1つ。
	 *
	 * @param player   人
	 * @param show     回（0 から）
	 * @param division 部門
	 * @param score    点数
	 * @param ribbon   賞（{@code gold} など）
	 * @param rank     同じ部門での順位（1 から）
	 * @param total    同じ部門に申し込んだ人の数
	 * @param theme    お題の ID（お題の部の時。ほかは空）
	 * @param village  村の品評会の申し込みか（賞金の倍率・花火・進捗。設計書 7.4.2）
	 */
	public record Result(UUID player, int show, String division, int score, String ribbon, int rank, int total, String theme, boolean village) {
		public static final Codec<Result> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.CODEC.fieldOf("player").forGetter(Result::player),
				Codec.INT.fieldOf("show").forGetter(Result::show),
				Codec.STRING.fieldOf("division").forGetter(Result::division),
				Codec.INT.fieldOf("score").forGetter(Result::score),
				Codec.STRING.fieldOf("ribbon").forGetter(Result::ribbon),
				Codec.INT.optionalFieldOf("rank", 1).forGetter(Result::rank),
				Codec.INT.optionalFieldOf("total", 1).forGetter(Result::total),
				Codec.STRING.optionalFieldOf("theme", "").forGetter(Result::theme),
				Codec.BOOL.optionalFieldOf("village", false).forGetter(Result::village)
		).apply(i, Result::new));

		public Result(UUID player, int show, String division, int score, String ribbon, int rank, int total, String theme) {
			this(player, show, division, score, ribbon, rank, total, theme, false);
		}
	}

	public static final Codec<ShowState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("show", -1).forGetter(s -> s.show),
			Codec.STRING.optionalFieldOf("theme", "").forGetter(s -> s.theme),
			Codec.STRING.optionalFieldOf("last_theme", "").forGetter(s -> s.lastTheme),
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, GlobalPos.CODEC).optionalFieldOf("signs", Map.of()).forGetter(s -> s.signs),
			Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(s -> s.entries),
			Result.CODEC.listOf().optionalFieldOf("pending", List.of()).forGetter(s -> s.pending),
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Result.CODEC.listOf()).optionalFieldOf("last_results", Map.of()).forGetter(s -> s.lastResults),
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING.listOf()).optionalFieldOf("trophies", Map.of()).forGetter(s -> s.trophies)
	).apply(i, ShowState::new));

	public static final SavedDataType<ShowState> TYPE = new SavedDataType<>(AkGarden.id("show"), ShowState::new, CODEC, null);

	/** 今の回（0 から。まだ始まっていなければ -1）。 */
	private int show = -1;
	private String theme = "";
	private String lastTheme = "";
	private final Map<UUID, GlobalPos> signs = new HashMap<>();
	private final List<Entry> entries = new ArrayList<>();
	private final List<Result> pending = new ArrayList<>();
	private final Map<UUID, List<Result>> lastResults = new HashMap<>();
	/** トロフィーを渡した部門（人ごと。設計書 7.5）。 */
	private final Map<UUID, List<String>> trophies = new HashMap<>();

	private ShowState() {
	}

	private ShowState(int show, String theme, String lastTheme, Map<UUID, GlobalPos> signs, List<Entry> entries, List<Result> pending,
					  Map<UUID, List<Result>> lastResults, Map<UUID, List<String>> trophies) {
		this.show = show;
		this.theme = theme;
		this.lastTheme = lastTheme;
		this.signs.putAll(signs);
		this.entries.addAll(entries);
		this.pending.addAll(pending);
		lastResults.forEach((k, v) -> this.lastResults.put(k, new ArrayList<>(v)));
		trophies.forEach((k, v) -> this.trophies.put(k, new ArrayList<>(v)));
	}

	public static ShowState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public int show() {
		return show;
	}

	public String theme() {
		return theme;
	}

	public String lastTheme() {
		return lastTheme;
	}

	/** 新しい回を始める。 */
	public void start(int show, String theme) {
		this.lastTheme = this.theme;
		this.show = show;
		this.theme = theme == null ? "" : theme;
		setDirty();
	}

	public void setTheme(String theme) {
		this.theme = theme == null ? "" : theme;
		setDirty();
	}

	public Map<UUID, GlobalPos> signs() {
		return signs;
	}

	public void setSign(UUID owner, GlobalPos pos) {
		signs.put(owner, pos);
		setDirty();
	}

	public List<Entry> entries() {
		return entries;
	}

	/** その人のその部門の申し込み（無ければ {@code null}）。 */
	public Entry entry(UUID player, String division) {
		for (Entry e : entries) if (e.player().equals(player) && e.division().equals(division)) return e;
		return null;
	}

	/** 申し込む。同じ部門の申し込みがあれば、点数の高い方を残す。残したのが今の申し込みなら {@code true}。 */
	public boolean enter(Entry entry) {
		Entry before = entry(entry.player(), entry.division());
		if (before != null && before.score() >= entry.score()) return false;
		if (before != null) entries.remove(before);
		entries.add(entry);
		setDirty();
		return true;
	}

	/** 申し込みを全部取り出して消す（結果を出す時）。 */
	public List<Entry> takeEntries() {
		List<Entry> out = new ArrayList<>(entries);
		entries.clear();
		setDirty();
		return out;
	}

	public List<Result> pending() {
		return pending;
	}

	/** その人のまだ渡していない結果を取り出して消す。 */
	public List<Result> takePending(UUID player) {
		List<Result> out = new ArrayList<>();
		pending.removeIf(r -> {
			if (!r.player().equals(player)) return false;
			out.add(r);
			return true;
		});
		if (!out.isEmpty()) setDirty();
		return out;
	}

	public void addPending(Result r) {
		pending.add(r);
		setDirty();
	}

	public List<Result> lastResults(UUID player) {
		return lastResults.getOrDefault(player, List.of());
	}

	public void setLastResults(UUID player, List<Result> results) {
		lastResults.put(player, new ArrayList<>(results));
		setDirty();
	}

	/** その人がその部門のトロフィーをまだもらっていなければ、もらったことにして {@code true}（1人1部門に1回だけ）。 */
	public boolean awardTrophy(UUID player, String division) {
		List<String> got = trophies.computeIfAbsent(player, p -> new ArrayList<>());
		if (got.contains(division)) return false;
		got.add(division);
		setDirty();
		return true;
	}
}
