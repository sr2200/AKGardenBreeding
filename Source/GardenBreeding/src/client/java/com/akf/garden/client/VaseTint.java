package com.akf.garden.client;

import net.fabricmc.fabric.api.blockgetter.v2.FabricBlockGetter;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * 花瓶の花の頭の着色（設計書 5.10。モデルの {@code tintindex 0〜4} が何本目の花か）。色はブロックエンティティの描画用データ（色の並び）から取る。
 */
public record VaseTint(int index) implements BlockTintSource {
	private static final int WHITE = 0xFFFFFFFF;

	/** tintindex 0〜{@code count - 1} の着色。 */
	public static List<BlockTintSource> all(int count) {
		List<BlockTintSource> out = new ArrayList<>();
		for (int i = 0; i < count; i++) out.add(new VaseTint(i));
		return out;
	}

	@Override
	public int color(BlockState state) {
		return WHITE;
	}

	@Override
	public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
		Object data = ((FabricBlockGetter) level).getBlockEntityRenderData(pos);
		if (data instanceof int[] colors && index < colors.length && colors[index] >= 0) return 0xFF000000 | colors[index];
		return WHITE;
	}
}
