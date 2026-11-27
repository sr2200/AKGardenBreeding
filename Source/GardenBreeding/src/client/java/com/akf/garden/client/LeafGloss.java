package com.akf.garden.client;

import com.akf.garden.block.FlowerLook;
import net.fabricmc.fabric.api.blockgetter.v2.FabricBlockGetter;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 葉のつやの着色（設計書 4.5.3・5.4。モデルの {@code tintindex 1}）。つやの層は葉の中ほどの緑の上に置いた白い点で、
 * ふだんはその緑（{@link #LEAF}）を着色して見えなくし、よく合う花（{@link FlowerLook#glossy()}）だけ明るい黄緑（{@link #GLOSS}）にする。
 * 色は {@code tools/assets/gen.js} の GREEN.L とそろえる。
 */
public final class LeafGloss implements BlockTintSource {
	public static final LeafGloss INSTANCE = new LeafGloss();
	/** 葉の中ほどの緑（gen.js の GREEN.L）。 */
	static final int LEAF = 0xFF58A33C;
	/** つやの色。 */
	static final int GLOSS = 0xFFC2F29A;

	private LeafGloss() {
	}

	@Override
	public int color(BlockState state) {
		return LEAF;
	}

	@Override
	public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
		Object data = ((FabricBlockGetter) level).getBlockEntityRenderData(pos);
		return data instanceof FlowerLook look && look.glossy() ? GLOSS : LEAF;
	}
}
