package com.akf.garden.block;

import com.akf.garden.component.GenomeData;
import com.akf.garden.component.PollenData;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.registry.ModBlockEntities;
import net.fabricmc.fabric.api.blockgetter.v2.RenderDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;

/**
 * 品種の花のブロックエンティティ（設計書 10章）：遺伝子（{@code genome}）と持ち主（{@code owner}）、受粉した時の父（{@code pollen}）を持つ。
 * 遺伝子は着色に使うので、クライアントにも送る。描画用のデータ（{@link #getRenderData()}）は花びらの色。
 */
public class BreedFlowerBlockEntity extends BlockEntity implements RenderDataBlockEntity {
	private GenomeData genome;
	private UUID owner;
	/** 受粉した時の父の情報（設計書 10章）。受粉していなければ {@code null}。 */
	private PollenData pollen;
	/** 花びらの色（0xRRGGBB）。遺伝子が無い時は {@code -1}。 */
	private int petalColor = -1;

	public BreedFlowerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.BREED_FLOWER, pos, state);
	}

	public GenomeData genome() {
		return genome;
	}

	public UUID owner() {
		return owner;
	}

	/** 遺伝子と持ち主を入れて、クライアントに知らせる。 */
	public void setData(GenomeData genome, UUID owner) {
		this.genome = genome;
		this.owner = owner;
		updateColor();
		setChanged();
		if (level != null && !level.isClientSide()) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	public PollenData pollen() {
		return pollen;
	}

	/** 受粉した時の父を入れる（{@code null} で消す）。父の情報は表示に使わないので、クライアントには知らせない。 */
	public void setPollen(PollenData pollen) {
		this.pollen = pollen;
		setChanged();
	}

	private void updateColor() {
		petalColor = genome == null ? -1 : ColorMap.DEFAULT.rgb(Phenotype.of(genome.genome()));
	}

	@Override
	public Object getRenderData() {
		return petalColor;
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		genome = input.read("genome", GenomeData.CODEC).orElse(null);
		owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		pollen = input.read("pollen", PollenData.CODEC).orElse(null);
		int before = petalColor;
		updateColor();
		// クライアントで遺伝子が届いた時：色が変わったら描き直す
		if (level != null && level.isClientSide() && before != petalColor) {
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (genome != null) output.store("genome", GenomeData.CODEC, genome);
		if (owner != null) output.store("owner", UUIDUtil.CODEC, owner);
		if (pollen != null) output.store("pollen", PollenData.CODEC, pollen);
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
