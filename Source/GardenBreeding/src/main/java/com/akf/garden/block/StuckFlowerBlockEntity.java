package com.akf.garden.block;

import com.akf.garden.core.appearance.SpecialTint;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.data.GardenColors;
import com.akf.garden.item.CutFlowerItem;
import com.akf.garden.registry.ModBlockEntities;
import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * 挿した切り花のブロックエンティティ（設計書 5.1.5・10章）：挿した切り花そのもの（{@code item}）を1つ持つ。遺伝子と持ち主は持たない。
 * 花びらの色は見た目のキーから出す（描画用のデータ）。付加情報を変えずに戻すので、アイテムのまま持つ。
 */
public class StuckFlowerBlockEntity extends BlockEntity implements RenderDataBlockEntity {
	private ItemStack item = ItemStack.EMPTY;
	private int petalColor = -1;

	public StuckFlowerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STUCK_FLOWER, pos, state);
	}

	public ItemStack item() {
		return item;
	}

	/** 見た目のキー（読めなければ {@code null}）。 */
	public VarietyKey variety() {
		return item.isEmpty() ? null : CutFlowerItem.variety(item);
	}

	public void setItem(ItemStack stack) {
		item = stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
		updateColor();
		setChanged();
		if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
	}

	/** 切り花を取り出す（抜く時。壊した時に二重に落ちないように空にする）。 */
	public ItemStack takeItem() {
		ItemStack out = item;
		item = ItemStack.EMPTY;
		setChanged();
		return out;
	}

	private void updateColor() {
		VarietyKey key = variety();
		petalColor = key == null ? -1
				: SpecialTint.apply(GardenColors.get().rgb(key.color(), key.depth()), key.special(), SpecialTint.shiftOf(worldPosition.asLong()));
	}

	@Override
	public Object getRenderData() {
		return new FlowerLook(petalColor, false);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		item = input.read("item", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		int before = petalColor;
		updateColor();
		if (level != null && level.isClientSide() && before != petalColor) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!item.isEmpty()) output.store("item", ItemStack.CODEC, item);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderGetter.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
