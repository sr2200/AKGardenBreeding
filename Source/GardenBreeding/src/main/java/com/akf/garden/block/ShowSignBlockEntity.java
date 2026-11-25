package com.akf.garden.block;

import com.akf.garden.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;

/** 品評会の看板のブロックエンティティ（設計書 7.5・10章）：持ち主（立てた人）だけを持つ。 */
public class ShowSignBlockEntity extends BlockEntity {
	private UUID owner;

	public ShowSignBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SHOW_SIGN, pos, state);
	}

	public UUID owner() {
		return owner;
	}

	public void setOwner(UUID owner) {
		this.owner = owner;
		setChanged();
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (owner != null) output.store("owner", UUIDUtil.CODEC, owner);
	}
}
