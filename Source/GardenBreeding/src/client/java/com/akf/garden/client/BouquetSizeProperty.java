package com.akf.garden.client;

import com.akf.garden.component.BouquetData;
import com.akf.garden.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * アイテムモデルの選び方 {@code {"property": "ak_garden:bouquet_size"}}：花束の花の本数（{@code "3"}〜{@code "5"}。設計書 5.10）。
 * 本数ごとに花の頭の並べ方を変える。付加情報が無ければ空の文字。
 */
public record BouquetSizeProperty() implements SelectItemModelProperty<String> {
	public static final SelectItemModelProperty.Type<BouquetSizeProperty, String> TYPE =
			SelectItemModelProperty.Type.create(MapCodec.unit(new BouquetSizeProperty()), Codec.STRING);

	@Override
	public String get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext context) {
		BouquetData data = stack.get(ModDataComponents.BOUQUET);
		return data == null ? "" : Integer.toString(data.flowers().size());
	}

	@Override
	public Codec<String> valueCodec() {
		return Codec.STRING;
	}

	@Override
	public SelectItemModelProperty.Type<BouquetSizeProperty, String> type() {
		return TYPE;
	}
}
