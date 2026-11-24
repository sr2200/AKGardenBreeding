package com.akf.garden.block;

import net.minecraft.world.level.block.Block;

/**
 * 花壇の土（設計書 5.1）。品種の花はこの上にだけ植えられる。骨粉は効かない（育つ速さは適合度と土で決まる）。
 * 腐葉土をまく・湿った土・砂の混じった土は段階4で足す。
 */
public class FlowerbedSoilBlock extends Block {
	public FlowerbedSoilBlock(Properties properties) {
		super(properties);
	}
}
