package com.akf.garden.state;

import com.akf.garden.component.GenomeData;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 1人分の図鑑（設計書 6章・10章）。サーバーの {@link AlmanacState} が持ち、図鑑の画面を開く時にその人へ送る（クライアントは表示だけ）。
 */
public final class PlayerAlmanac {
	/** 変わり咲きの欄に残す数。 */
	public static final int MAX_SPORTS = 32;
	/** 家系図の欄に残す数。 */
	public static final int MAX_INSPECTED = 16;
	/** 庭の日記に残す数（設計書 6.7）。 */
	public static final int MAX_DIARY = 200;

	/**
	 * 見た目の品種1つの記録。
	 *
	 * @param firstDay       初めて咲かせた日（ゲームの日。1日目から）
	 * @param count          咲かせた数
	 * @param bestGeneration 一番長く続けた見える世代
	 */
	public record VarietyRecord(int firstDay, int count, int bestGeneration) {
		public static final Codec<VarietyRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.optionalFieldOf("first_day", 1).forGetter(VarietyRecord::firstDay),
				Codec.INT.optionalFieldOf("count", 1).forGetter(VarietyRecord::count),
				Codec.INT.optionalFieldOf("best_generation", 0).forGetter(VarietyRecord::bestGeneration)
		).apply(i, VarietyRecord::new));
	}

	/**
	 * 名前付き品種1つの記録（設計書 6.1・10章）。0.1.0 までの図鑑は日の数だけを持つので、その形も読む。
	 *
	 * @param day     初めて咲かせた日
	 * @param variety 咲いた株の見た目のキー（図鑑の絵に使う。古い記録は空）
	 * @param where   初めて咲いた所（古い記録は無い）
	 */
	public record NamedRecord(int day, String variety, Optional<GlobalPos> where) {
		private static final Codec<NamedRecord> FULL = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.optionalFieldOf("day", 1).forGetter(NamedRecord::day),
				Codec.STRING.optionalFieldOf("variety", "").forGetter(NamedRecord::variety),
				GlobalPos.CODEC.optionalFieldOf("where").forGetter(NamedRecord::where)
		).apply(i, NamedRecord::new));
		/** 古い形（日の数だけ）も読む。書く時はいつも新しい形。 */
		public static final Codec<NamedRecord> CODEC = Codec.either(FULL, Codec.INT).xmap(
				e -> e.map(r -> r, NamedRecord::of), Either::left);

		/** 日だけの記録（古い図鑑・図鑑を埋めるコマンド）。 */
		public static NamedRecord of(int day) {
			return new NamedRecord(day, "", Optional.empty());
		}
	}

	/** 日つきの1行（変わり咲きの欄）。 */
	public record Dated(String id, int day) {
		public static final Codec<Dated> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("id").forGetter(Dated::id),
				Codec.INT.optionalFieldOf("day", 1).forGetter(Dated::day)
		).apply(i, Dated::new));
	}

	/**
	 * 虫めがねで調べた株の記録（家系図の欄）。
	 *
	 * @param plantId 株の番号
	 * @param strain  系統
	 * @param genome  調べた時の遺伝の情報（見た目・先祖・世代・近交・家系・登録番号に使う）
	 * @param day     調べた日
	 */
	public record Inspected(long plantId, String strain, GenomeData genome, int day) {
		public static final Codec<Inspected> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.LONG.optionalFieldOf("plant_id", 0L).forGetter(Inspected::plantId),
				Codec.STRING.fieldOf("strain").forGetter(Inspected::strain),
				GenomeData.CODEC.fieldOf("genome").forGetter(Inspected::genome),
				Codec.INT.optionalFieldOf("day", 1).forGetter(Inspected::day)
		).apply(i, Inspected::new));
	}

	/**
	 * 庭の日記の1件（設計書 6.7）。文はクライアントで言語ファイルから作る。
	 *
	 * @param day  ゲームの日
	 * @param kind 種類（{@code start}・{@code first_bloom} など）
	 * @param args 中身（系統・見た目のキー・ID・バイオームなど。種類ごとに決まる）
	 */
	public record DiaryEntry(int day, String kind, List<String> args) {
		public static final Codec<DiaryEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.optionalFieldOf("day", 1).forGetter(DiaryEntry::day),
				Codec.STRING.fieldOf("kind").forGetter(DiaryEntry::kind),
				Codec.STRING.listOf().optionalFieldOf("args", List.of()).forGetter(DiaryEntry::args)
		).apply(i, DiaryEntry::new));

		public DiaryEntry {
			args = List.copyOf(args);
		}
	}

	public static final Codec<PlayerAlmanac> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, VarietyRecord.CODEC).optionalFieldOf("varieties", Map.of()).forGetter(a -> a.varieties),
			Codec.unboundedMap(Codec.STRING, NamedRecord.CODEC).optionalFieldOf("named", Map.of()).forGetter(a -> a.named),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("land", Map.of()).forGetter(a -> a.land),
			Dated.CODEC.listOf().optionalFieldOf("sports", List.of()).forGetter(a -> a.sports),
			Codec.STRING.listOf().optionalFieldOf("rare", List.of()).forGetter(a -> List.copyOf(a.rare)),
			Codec.INT.optionalFieldOf("longest_generation", 0).forGetter(a -> a.longestGeneration),
			Inspected.CODEC.listOf().optionalFieldOf("inspected", List.of()).forGetter(a -> a.inspected),
			Codec.INT.listOf().optionalFieldOf("grown_registered", List.of()).forGetter(a -> List.copyOf(a.grownRegistered)),
			Codec.STRING.listOf().optionalFieldOf("progress", List.of()).forGetter(a -> List.copyOf(a.progress)),
			DiaryEntry.CODEC.listOf().optionalFieldOf("diary", List.of()).forGetter(a -> a.diary)
	).apply(i, PlayerAlmanac::new));

	public static final StreamCodec<ByteBuf, PlayerAlmanac> STREAM_CODEC = ByteBufCodecs.fromCodecTrusted(CODEC);

	private final Map<String, VarietyRecord> varieties = new LinkedHashMap<>();
	private final Map<String, NamedRecord> named = new LinkedHashMap<>();
	private final Map<String, Integer> land = new LinkedHashMap<>();
	private final List<Dated> sports = new ArrayList<>();
	private final Set<String> rare = new LinkedHashSet<>();
	private int longestGeneration;
	private final List<Inspected> inspected = new ArrayList<>();
	private final Set<Integer> grownRegistered = new LinkedHashSet<>();
	private final Set<String> progress = new LinkedHashSet<>();
	private final List<DiaryEntry> diary = new ArrayList<>();

	public PlayerAlmanac() {
	}

	private PlayerAlmanac(Map<String, VarietyRecord> varieties, Map<String, NamedRecord> named, Map<String, Integer> land, List<Dated> sports,
						  List<String> rare, int longestGeneration, List<Inspected> inspected, List<Integer> grownRegistered, List<String> progress,
						  List<DiaryEntry> diary) {
		this.varieties.putAll(varieties);
		this.named.putAll(named);
		this.land.putAll(land);
		this.sports.addAll(sports);
		this.rare.addAll(rare);
		this.longestGeneration = longestGeneration;
		this.inspected.addAll(inspected);
		this.grownRegistered.addAll(grownRegistered);
		this.progress.addAll(progress);
		this.diary.addAll(diary);
	}

	// ---- 読む

	public Map<String, VarietyRecord> varieties() {
		return varieties;
	}

	public Map<String, NamedRecord> named() {
		return named;
	}

	public Map<String, Integer> land() {
		return land;
	}

	public List<Dated> sports() {
		return sports;
	}

	public Set<String> rare() {
		return rare;
	}

	public int longestGeneration() {
		return longestGeneration;
	}

	public List<Inspected> inspected() {
		return inspected;
	}

	public Set<Integer> grownRegistered() {
		return grownRegistered;
	}

	public Set<String> progress() {
		return progress;
	}

	/** 庭の日記（新しい順）。 */
	public List<DiaryEntry> diary() {
		return diary;
	}

	// ---- 書く

	/** 咲いた見た目の品種を載せる。初めてなら {@code true}。 */
	public boolean recordBloom(String variety, int day, int visibleGeneration) {
		VarietyRecord before = varieties.get(variety);
		if (visibleGeneration > longestGeneration) longestGeneration = visibleGeneration;
		if (before == null) {
			varieties.put(variety, new VarietyRecord(day, 1, visibleGeneration));
			return true;
		}
		varieties.put(variety, new VarietyRecord(before.firstDay(), before.count() + 1, Math.max(before.bestGeneration(), visibleGeneration)));
		return false;
	}

	/** 名前付き品種を載せる（日だけ）。初めてなら {@code true}。 */
	public boolean addNamed(String id, int day) {
		return named.putIfAbsent(id, NamedRecord.of(day)) == null;
	}

	/** 名前付き品種を、咲いた株の見た目のキーと咲いた所と一緒に載せる（設計書 6.1）。初めてなら {@code true}。 */
	public boolean addNamed(String id, int day, String variety, GlobalPos where) {
		return named.putIfAbsent(id, new NamedRecord(day, variety, Optional.ofNullable(where))) == null;
	}

	/** 土地の品種を載せる。初めてなら {@code true}。 */
	public boolean addLand(String biome, int day) {
		return land.putIfAbsent(biome, day) == null;
	}

	/** 変わり咲きを載せる（新しい順に {@link #MAX_SPORTS} まで）。 */
	public void addSport(String variety, int day) {
		sports.addFirst(new Dated(variety, day));
		while (sports.size() > MAX_SPORTS) sports.removeLast();
	}

	/** まれな遺伝子（{@code rainbow}・{@code glow}）に印を付ける。初めてなら {@code true}。 */
	public boolean addRare(String id) {
		return rare.add(id);
	}

	/** 育てたことのある登録品種に印を付ける。 */
	public boolean addGrown(int registered) {
		return grownRegistered.add(registered);
	}

	/** 調べた株を家系図の欄に入れる（同じ株の番号なら入れ替え、新しい順に {@link #MAX_INSPECTED} まで）。 */
	public void addInspected(Inspected record) {
		if (record.plantId() != 0L) inspected.removeIf(r -> r.plantId() == record.plantId());
		inspected.addFirst(record);
		while (inspected.size() > MAX_INSPECTED) inspected.removeLast();
	}

	/** 進捗の印を付ける。初めてなら {@code true}。 */
	public boolean flag(String event) {
		return progress.add(event);
	}

	/** 庭の日記に書く（新しい順に {@link #MAX_DIARY} まで、設計書 6.7）。 */
	public void addDiary(int day, String kind, String... args) {
		diary.addFirst(new DiaryEntry(day, kind, List.of(args)));
		while (diary.size() > MAX_DIARY) diary.removeLast();
	}

	/** 全部消す（{@code /akgarden almanac clear}）。 */
	public void clear() {
		varieties.clear();
		named.clear();
		land.clear();
		sports.clear();
		rare.clear();
		longestGeneration = 0;
		inspected.clear();
		grownRegistered.clear();
		progress.clear();
		diary.clear();
	}
}
