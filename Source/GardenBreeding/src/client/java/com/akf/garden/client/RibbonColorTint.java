package com.akf.garden.client;

import com.akf.garden.component.RibbonData;
import com.akf.garden.core.show.ThemeEmblem;
import com.akf.garden.registry.ModDataComponents;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * お題のリボンの絵柄の着色（アイテムモデルの {@code tints} に {@code {"type": "ak_garden:ribbon_color"}}。設計書 7.5）：
 * リボンの付加情報 {@code ak_garden:ribbon} の色。無ければこげ茶。
 */
public record RibbonColorTint() implements ItemTintSource {
	public static final MapCodec<RibbonColorTint> CODEC = MapCodec.unit(new RibbonColorTint());

	@Override
	public int calculate(ItemStack stack, ClientLevel level, LivingEntity owner) {
		RibbonData data = stack.get(ModDataComponents.RIBBON);
		int rgb = data == null ? ThemeEmblem.NO_COLOR : data.color().orElse(ThemeEmblem.NO_COLOR);
		return 0xFF000000 | rgb;
	}

	@Override
	public MapCodec<RibbonColorTint> type() {
		return CODEC;
	}
}
