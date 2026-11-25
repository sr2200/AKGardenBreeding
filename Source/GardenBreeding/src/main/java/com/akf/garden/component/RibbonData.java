package com.akf.garden.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

/**
 * データコンポーネント {@code ak_garden:ribbon}（品評会のリボン、設計書 7.5）：どの回の、どの部門で、何点だったか。お題の部ならお題の名前。
 *
 * @param show     回（1 から。表示のまま）
 * @param division 部門（{@code single}・{@code garden}・{@code theme}）
 * @param score    点数
 * @param theme    お題の名前（お題の部の時だけ）
 */
public record RibbonData(int show, String division, int score, Optional<Component> theme) {
	public static final Codec<RibbonData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("show").forGetter(RibbonData::show),
			Codec.STRING.fieldOf("division").forGetter(RibbonData::division),
			Codec.INT.fieldOf("score").forGetter(RibbonData::score),
			ComponentSerialization.CODEC.optionalFieldOf("theme").forGetter(RibbonData::theme)
	).apply(i, RibbonData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, RibbonData> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, RibbonData::show,
			ByteBufCodecs.STRING_UTF8, RibbonData::division,
			ByteBufCodecs.VAR_INT, RibbonData::score,
			ComponentSerialization.OPTIONAL_STREAM_CODEC, RibbonData::theme,
			RibbonData::new);
}
