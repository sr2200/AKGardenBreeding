package com.akf.garden.client;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.SpecialTint;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.registry.ModDataComponents;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * アイテムの花びらの着色（アイテムモデルの {@code tints} に {@code {"type": "ak_garden:flower_color"}}）。
 * 株は遺伝子（{@code ak_garden:genome}）から、切り花は見た目のキー（{@code ak_garden:variety}）から色を出す。
 */
public record FlowerItemTint() implements ItemTintSource {
	public static final MapCodec<FlowerItemTint> CODEC = MapCodec.unit(new FlowerItemTint());
	private static final int WHITE = 0xFFFFFFFF;

	@Override
	public int calculate(ItemStack stack, ClientLevel level, LivingEntity owner) {
		GenomeData genome = stack.get(ModDataComponents.GENOME);
		if (genome != null) {
			Phenotype look = Phenotype.of(genome.genome());
			return 0xFF000000 | SpecialTint.apply(ColorMap.DEFAULT.rgb(look), look.special(), SpecialTint.ITEM_SHIFT);
		}
		VarietyKey key = VarietyKey.parse(stack.get(ModDataComponents.VARIETY));
		if (key != null) return 0xFF000000 | SpecialTint.apply(ColorMap.DEFAULT.rgb(key.color(), key.depth()), key.special(), SpecialTint.ITEM_SHIFT);
		return WHITE;
	}

	@Override
	public MapCodec<FlowerItemTint> type() {
		return CODEC;
	}
}
