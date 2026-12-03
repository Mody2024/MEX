package dev.almuddaththir.mex.block;

import dev.almuddaththir.mex.entity.VaultlingEntity;
import dev.almuddaththir.mex.machine.TileVaultStation;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;

/**
 * Vault Station: the Vaultling's home and its unloading target.
 *
 * <p>Use: claims the station, binds nearby owned Vaultlings and reports its link count.
 * Sneak-use: clears every deposit link. Containers are linked with the Vault Linker.</p>
 */
public final class VaultStationBlock extends Block {
    public VaultStationBlock() {
        super(Block.Properties.create(Material.IRON).hardnessAndResistance(4.0F, 6.0F)
            .sound(SoundType.METAL).setRequiresTool());
    }

    @Override
    public boolean hasTileEntity(BlockState state) {
        return true;
    }

    @Nullable
    @Override
    public TileEntity createTileEntity(BlockState state, IBlockReader world) {
        return new TileVaultStation();
    }

    @Override
    public ActionResultType onBlockActivated(BlockState state, World world, BlockPos pos,
                                             PlayerEntity player, Hand hand,
                                             BlockRayTraceResult hit) {
        if (world.isRemote) {
            return ActionResultType.SUCCESS;
        }
        TileEntity raw = world.getTileEntity(pos);
        if (!(raw instanceof TileVaultStation)) {
            return ActionResultType.PASS;
        }
        TileVaultStation station = (TileVaultStation) raw;
        if (!station.claim(player)) {
            player.sendMessage(new TranslationTextComponent(
                "message.mex.vault_station.not_owner"), player.getUniqueID());
            return ActionResultType.FAIL;
        }

        if (player.isSecondaryUseActive()) {
            return handleLinkMode(world, pos, player, station);
        }

        int assigned = 0;
        for (VaultlingEntity vaultling : world.getEntitiesWithinAABB(VaultlingEntity.class,
                new net.minecraft.util.math.AxisAlignedBB(pos).grow(8.0D))) {
            if (vaultling.isOwner(player)) {
                vaultling.setHome(pos);
                assigned++;
            }
        }
        player.sendMessage(new TranslationTextComponent("message.mex.vault_station.ready",
            station.getLinks().size(), assigned), player.getUniqueID());
        return ActionResultType.CONSUME;
    }

    /**
     * Sneak-use clears the station's links. Linking individual containers is the Vault
     * Linker's job, so this stays a single unambiguous reset action.
     */
    private ActionResultType handleLinkMode(World world, BlockPos pos, PlayerEntity player,
                                            TileVaultStation station) {
        int cleared = station.getLinks().size();
        for (BlockPos link : station.getLinks()) {
            station.unlink(link, player);
        }
        world.playSound(null, pos, dev.almuddaththir.mex.registry.MexSounds.VAULTLING_LINK.get(),
            SoundCategory.BLOCKS, 0.7F, 1.0F);
        player.sendMessage(new TranslationTextComponent("message.mex.vault_station.cleared", cleared),
            player.getUniqueID());
        world.playSound(null, pos, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS, 0.6F, 0.8F);
        return ActionResultType.CONSUME;
    }
}
