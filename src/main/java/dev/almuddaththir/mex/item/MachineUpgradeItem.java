package dev.almuddaththir.mex.item;

import dev.almuddaththir.mex.machine.MachineUpgrade;
import dev.almuddaththir.mex.machine.TileMachineBase;
import dev.almuddaththir.mex.registry.MexItems;
import java.util.List;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/**
 * An installable machine module. Right-click a MEX machine to fit it into the module
 * rack; the module is consumed. Sneak-right-click removes the most recently fitted
 * module and hands it back, so nothing is ever lost.
 *
 * <p>A machine holds {@link TileMachineBase#UPGRADE_SLOTS} modules at once and their
 * trade-offs stack: two Speed Coils make a machine very fast and very hot. Fitting the
 * same module twice is refused, so the rack rewards mixing different modules.</p>
 */
public class MachineUpgradeItem extends Item {
    private final MachineUpgrade upgrade;

    public MachineUpgradeItem(MachineUpgrade upgrade) {
        super(new Properties().group(ItemGroup.MISC).maxStackSize(1));
        this.upgrade = upgrade;
    }

    public MachineUpgrade getUpgrade() {
        return upgrade;
    }

    @Override
    public ActionResultType onItemUse(ItemUseContext context) {
        World world = context.getWorld();
        BlockPos pos = context.getPos();
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileMachineBase)) {
            return ActionResultType.PASS;
        }
        TileMachineBase machine = (TileMachineBase) tile;
        PlayerEntity player = context.getPlayer();
        if (world.isRemote) {
            return ActionResultType.SUCCESS;
        }
        if (player != null && player.isSneaking()) {
            String removed = machine.removeLastUpgrade();
            if (removed.isEmpty()) {
                player.sendStatusMessage(
                    new TranslationTextComponent("message.mex.upgrade_none"), true);
                return ActionResultType.PASS;
            }
            giveModule(player, world, pos, removed);
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, SoundCategory.BLOCKS, 0.7F, 1.2F);
            player.sendStatusMessage(new TranslationTextComponent("message.mex.upgrade_removed",
                new TranslationTextComponent(MachineUpgrade.byId(removed).getTranslationKey())), true);
            return ActionResultType.CONSUME;
        }
        if (machine.hasUpgrade(upgrade.getId())) {
            if (player != null) {
                player.sendStatusMessage(new TranslationTextComponent("message.mex.upgrade_duplicate",
                    new TranslationTextComponent(upgrade.getTranslationKey())), true);
            }
            return ActionResultType.PASS;
        }
        if (machine.getUpgradeCount() >= TileMachineBase.UPGRADE_SLOTS) {
            if (player != null) {
                player.sendStatusMessage(new TranslationTextComponent("message.mex.upgrade_full",
                    new StringTextComponent(String.valueOf(TileMachineBase.UPGRADE_SLOTS))), true);
            }
            return ActionResultType.PASS;
        }
        if (!machine.installUpgrade(upgrade.getId())) {
            return ActionResultType.PASS;
        }
        context.getItem().shrink(1);
        if (player != null) {
            player.sendStatusMessage(new TranslationTextComponent("message.mex.upgrade_installed",
                new TranslationTextComponent(upgrade.getTranslationKey()),
                new StringTextComponent(machine.getUpgradeCount() + "/" + TileMachineBase.UPGRADE_SLOTS)), true);
        }
        world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.6F, 1.4F);
        return ActionResultType.CONSUME;
    }

    /** Returns a module to the player, dropping it on the machine if the inventory is full. */
    private static void giveModule(PlayerEntity player, World world, BlockPos pos, String id) {
        ItemStack stack = new ItemStack(MexItems.MACHINE_UPGRADES.get(id).get());
        if (!player.inventory.addItemStackToInventory(stack)) {
            net.minecraft.inventory.InventoryHelper.spawnItemStack(world, pos.getX() + 0.5D,
                pos.getY() + 1.0D, pos.getZ() + 0.5D, stack);
        }
    }

    @Override
    public void addInformation(ItemStack stack, World world, List<ITextComponent> tooltip,
                               ITooltipFlag flag) {
        tooltip.add(new TranslationTextComponent("item.mex." + upgrade.getId() + ".desc")
            .mergeStyle(TextFormatting.GRAY));
        tooltip.add(new TranslationTextComponent("message.mex.upgrade_hint")
            .mergeStyle(TextFormatting.DARK_GRAY, TextFormatting.ITALIC));
    }
}
