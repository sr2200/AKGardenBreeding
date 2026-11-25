package com.akf.garden.data;

import com.akf.garden.component.GoalData;
import com.akf.garden.core.goal.Goal;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 品評会のお題（設計書 7.4.1・9.3）。データパック {@code data/<名前空間>/ak_garden/theme/*.json} からサーバーが読む。
 */
public final class ShowThemes {
	/**
	 * お題1つ。
	 *
	 * @param id         ID（ファイルの場所）
	 * @param name       名前
	 * @param goal       目指す姿
	 * @param biome      咲いた土地（{@code null} ならどこでもよい）
	 * @param difficulty 難しさ（1〜3）
	 */
	public record Theme(Identifier id, Component name, Goal goal, String biome, int difficulty) {
	}

	/** データパックの1ファイル。 */
	public record Definition(Component name, Goal goal, Optional<String> biome, int difficulty) {
		public static final Codec<Definition> CODEC = RecordCodecBuilder.create(i -> i.group(
				ComponentSerialization.CODEC.fieldOf("name").forGetter(Definition::name),
				GoalData.CODEC.fieldOf("goal").forGetter(Definition::goal),
				Codec.STRING.optionalFieldOf("biome").forGetter(Definition::biome),
				Codec.intRange(1, 3).optionalFieldOf("difficulty", 1).forGetter(Definition::difficulty)
		).apply(i, Definition::new));
	}

	private static volatile List<Theme> all = List.of();

	private ShowThemes() {
	}

	public static void replace(List<Theme> loaded) {
		List<Theme> list = new ArrayList<>(loaded);
		list.sort(Comparator.comparing(t -> t.id().toString()));
		all = List.copyOf(list);
	}

	public static List<Theme> all() {
		return all;
	}

	public static Theme byId(String id) {
		for (Theme t : all) if (t.id().toString().equals(id)) return t;
		return null;
	}
}
