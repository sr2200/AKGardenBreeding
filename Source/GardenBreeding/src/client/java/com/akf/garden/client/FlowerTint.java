package com.akf.garden.client;

import net.fabricmc.fabric.api.blockgetter.v2.FabricBlockGetter;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 品種の花の花びらの着色（設計書 5.4。モデルの {@code tintindex 0}）。色はブロックエンティティの描画用データ
 * （{@code BreedFlowerBlockEntity#getRenderData}）から取る。遺伝子がまだ届いていない時は白。
 */
public final class FlowerTint implements BlockTintSource {
	public static final FlowerTint INSTANCE = new FlowerTint();
	private static final int WHITE = 0xFFFFFFFF;

	private FlowerTint() {
	}

	@Override
	public int color(BlockState state) {
		return WHITE;
	}

	@Override
	public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
		Object data = ((FabricBlockGetter) level).getBlockEntityRenderData(pos);
		if (data instanceof Integer rgb && rgb >= 0) return 0xFF000000 | rgb;
		return WHITE;
	}
}
