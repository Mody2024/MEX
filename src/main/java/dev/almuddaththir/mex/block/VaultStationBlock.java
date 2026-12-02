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
 * Sneak-use with an empty hand while pointing at a chest-like block: toggles that block as a
 * deposit target. Sneak-use the station itself: clears all links.</p>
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

    private ActionResultType handleLinkMode(World world, BlockPos pos, PlayerEntity player,
                                            TileVaultStation station) {
        BlockRayTraceResult ray = net.minecraft.util.math.RayTraceContext.rayTrace(
            player.getEyePosition(1.0F), player.getEyePosition(1.0F)
                .add(player.getLookVec().scale(6.0D)),
            net.minecraft.util.math.RayTraceContext.BlockMode.OUTLINE, player);
        BlockPos target = ray.getType() == net.minecraft.util.math.RayTraceResult.Type.BLOCK
            ? ray.getPos() : null;
        if (target == null || target.equals(pos)) {
            // Aiming at the station itself clears the link list.
            int cleared = station.getLinks().size();
            for (BlockPos link : station.getLinks()) {
                station.unlink(link, player);
            }
            player.sendMessage(new TranslationTextComponent(
                "message.mex.vault_station.cleared", cleared), player.getUniqueID());
            world.playSound(null, pos, SoundEvents.BLOCK_LEVER_CLICK, SoundCategory.BLOCKS,
                0.6F, 0.8F);
            return ActionResultType.CONSUME;
        }
        if (station.getLinks().contains(target)) {
            station.unlink(target, player);
            player.sendMessage(new TranslationTextComponent(
                "message.mex.vault_station.unlinked", target.getX(), target.getY(),
                target.getZ()), player.getUniqueID());
        } else if (station.link(target, player)) {
            player.sendMessage(new TranslationTextComponent(
                "message.mex.vault_station.linked", target.getX(), target.getY(), target.getZ()),
                player.getUniqueID());
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, SoundCategory.BLOCKS,
                0.5F, 1.4F);
        } else {
            player.sendMessage(new TranslationTextComponent(
                "message.mex.vault_station.link_failed"), player.getUniqueID());
            return ActionResultType.FAIL;
        }
        return ActionResultType.CONSUME;
    }
}
