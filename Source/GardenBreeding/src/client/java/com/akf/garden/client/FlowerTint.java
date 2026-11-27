package com.akf.garden.client;

import com.akf.garden.block.FlowerLook;
import net.fabricmc.fabric.api.blockgetter.v2.FabricBlockGetter;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 花びらの着色（設計書 5.4。モデルの {@code tintindex 0}）。色はブロックエンティティの描画用データ（{@link FlowerLook}）から取る。
 * 品種の花・鉢植え台・挿した切り花で使う。遺伝子がまだ届いていない時は白。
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
		if (data instanceof FlowerLook look && look.petal() >= 0) return 0xFF000000 | look.petal();
		return WHITE;
	}
}
