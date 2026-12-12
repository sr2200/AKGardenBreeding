package com.akf.garden.client;

import com.akf.garden.core.appearance.SpecialTint;
import com.akf.garden.item.Bouquets;
import com.akf.garden.registry.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * 花束・花冠の花の頭の着色（アイテムモデルの {@code tints} に {@code {"type": "ak_garden:bouquet_color", "index": 2}}。設計書 5.10）。
 * {@code ak_garden:bouquet} の {@code index} 本目の花の色。その花が無ければ白。
 */
public record BouquetTint(int index) implements ItemTintSource {
	public static final MapCodec<BouquetTint> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.intRange(0, 15).fieldOf("index").forGetter(BouquetTint::index)
	).apply(i, BouquetTint::new));
	private static final int WHITE = 0xFFFFFFFF;

	@Override
	public int calculate(ItemStack stack, ClientLevel level, LivingEntity owner) {
		int rgb = Bouquets.petalColor(stack.get(ModDataComponents.BOUQUET), index, SpecialTint.ITEM_SHIFT);
		return rgb < 0 ? WHITE : 0xFF000000 | rgb;
	}

	@Override
	public MapCodec<BouquetTint> type() {
		return CODEC;
	}
}
