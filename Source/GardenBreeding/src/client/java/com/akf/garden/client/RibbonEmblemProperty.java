package com.akf.garden.client;

import com.akf.garden.component.RibbonData;
import com.akf.garden.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * アイテムモデルの選び方 {@code {"property": "ak_garden:ribbon_emblem"}}：リボン（{@code ak_garden:ribbon}）のお題の絵柄
 * （{@code snow} など。設計書 7.5）。お題の部でないリボンは空の文字。
 */
public record RibbonEmblemProperty() implements SelectItemModelProperty<String> {
	public static final SelectItemModelProperty.Type<RibbonEmblemProperty, String> TYPE =
			SelectItemModelProperty.Type.create(MapCodec.unit(new RibbonEmblemProperty()), Codec.STRING);

	@Override
	public String get(ItemStack stack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext context) {
		RibbonData data = stack.get(ModDataComponents.RIBBON);
		return data == null ? "" : data.emblem().orElse("");
	}

	@Override
	public Codec<String> valueCodec() {
		return Codec.STRING;
	}

	@Override
	public SelectItemModelProperty.Type<RibbonEmblemProperty, String> type() {
		return TYPE;
	}
}
