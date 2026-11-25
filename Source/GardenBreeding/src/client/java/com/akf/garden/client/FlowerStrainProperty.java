package com.akf.garden.client;

import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * アイテムモデルの選び方 {@code {"property": "ak_garden:strain"}}：切り花の見た目のキー（{@code ak_garden:variety}）の系統
 * （{@code tulip} など）。切り花の絵を系統ごとに変えるのに使う（設計書 5.4）。キーが無ければ空の文字。
 */
public record FlowerStrainProperty() implements SelectItemModelProperty<String> {
	public static final SelectItemModelProperty.Type<FlowerStrainProperty, String> TYPE =
			SelectItemModelProperty.Type.create(MapCodec.unit(new FlowerStrainProperty()), Codec.STRING);

	@Override
	public String get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext context) {
		VarietyKey key = VarietyKey.parse(stack.get(ModDataComponents.VARIETY));
		return key == null ? "" : key.strain();
	}

	@Override
	public Codec<String> valueCodec() {
		return Codec.STRING;
	}

	@Override
	public SelectItemModelProperty.Type<FlowerStrainProperty, String> type() {
		return TYPE;
	}
}
