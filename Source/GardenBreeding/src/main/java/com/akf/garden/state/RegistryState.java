package com.akf.garden.state;

import com.akf.garden.AkGarden;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 登録品種の名簿（SavedData {@code ak_garden:registry}、設計書 4.8.1・10章）。サーバー全体で1つ。
 */
public final class RegistryState extends SavedData {
	/** 品種名のいちばん長い文字数。 */
	public static final int MAX_NAME = 16;

	/**
	 * 登録品種1つ。
	 *
	 * @param id           登録番号（1 から）
	 * @param name         品種名
	 * @param creator      作った人
	 * @param creatorName  作った人の名前（登録した時のもの）
	 * @param registeredAt 登録した時刻（現実の時刻、ミリ秒）
	 * @param generation   登録した時の見える世代
	 * @param variety      見た目のキー
	 */
	public record Entry(int id, String name, UUID creator, String creatorName, long registeredAt, int generation, String variety) {
		public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("id").forGetter(Entry::id),
				Codec.STRING.fieldOf("name").forGetter(Entry::name),
				UUIDUtil.CODEC.fieldOf("creator").forGetter(Entry::creator),
				Codec.STRING.optionalFieldOf("creator_name", "").forGetter(Entry::creatorName),
				Codec.LONG.optionalFieldOf("registered_at", 0L).forGetter(Entry::registeredAt),
				Codec.INT.optionalFieldOf("generation", 0).forGetter(Entry::generation),
				Codec.STRING.fieldOf("variety").forGetter(Entry::variety)
		).apply(i, Entry::new));

		public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Entry::id,
				ByteBufCodecs.STRING_UTF8, Entry::name,
				UUIDUtil.STREAM_CODEC, Entry::creator,
				ByteBufCodecs.STRING_UTF8, Entry::creatorName,
				ByteBufCodecs.VAR_LONG, Entry::registeredAt,
				ByteBufCodecs.VAR_INT, Entry::generation,
				ByteBufCodecs.STRING_UTF8, Entry::variety,
				Entry::new);
	}

	public static final Codec<RegistryState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("next_id", 1).forGetter(s -> s.nextId),
			Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(s -> List.copyOf(s.entries.values()))
	).apply(i, RegistryState::new));

	public static final SavedDataType<RegistryState> TYPE = new SavedDataType<>(AkGarden.id("registry"), RegistryState::new, CODEC, null);

	private int nextId = 1;
	private final Map<Integer, Entry> entries = new LinkedHashMap<>();

	private RegistryState() {
	}

	private RegistryState(int nextId, List<Entry> list) {
		this.nextId = Math.max(1, nextId);
		for (Entry e : list) {
			entries.put(e.id(), e);
			this.nextId = Math.max(this.nextId, e.id() + 1);
		}
	}

	public static RegistryState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public Collection<Entry> all() {
		return entries.values();
	}

	public Entry byId(int id) {
		return entries.get(id);
	}

	/** 名前を整える（前後の空白を除く）。 */
	public static String clean(String name) {
		return name == null ? "" : name.strip();
	}

	/** 使える名前か（1〜{@link #MAX_NAME} 文字。文字数はコードポイントで数える）。制御文字と {@code §}（色・書式の記号）は使えない。 */
	public static boolean validName(String name) {
		String n = clean(name);
		int length = n.codePointCount(0, n.length());
		return length >= 1 && length <= MAX_NAME && n.chars().noneMatch(c -> Character.isISOControl(c) || c == '§');
	}

	/** 同じ名前（大文字・小文字は区別しない）がもうあるか。 */
	public boolean nameTaken(String name) {
		String n = clean(name).toLowerCase(Locale.ROOT);
		for (Entry e : entries.values()) if (e.name().toLowerCase(Locale.ROOT).equals(n)) return true;
		return false;
	}

	/** 登録する。名前は呼ぶ前に {@link #validName}・{@link #nameTaken} で調べておく。 */
	public Entry register(String name, UUID creator, String creatorName, long now, int generation, String variety) {
		Entry e = new Entry(nextId++, clean(name), creator, creatorName, now, generation, variety);
		entries.put(e.id(), e);
		setDirty();
		return e;
	}

	/** 名簿から消す。消したら {@code true}。 */
	public boolean remove(int id) {
		boolean removed = entries.remove(id) != null;
		if (removed) setDirty();
		return removed;
	}

	public List<Entry> list() {
		return new ArrayList<>(entries.values());
	}
}
