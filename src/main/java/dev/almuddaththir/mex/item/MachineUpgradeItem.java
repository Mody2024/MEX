package dev.almuddaththir.mex.item;

import dev.almuddaththir.mex.machine.MachineUpgrade;
import dev.almuddaththir.mex.machine.TileMachineBase;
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
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/**
 * An installable machine module. Right-click a MEX machine to fit it; the module is
 * consumed. Sneak-right-click removes the fitted module and returns it.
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
            String installed = machine.getUpgradeId();
            if (installed.isEmpty()) {
                return ActionResultType.PASS;
            }
            machine.installUpgrade("");
            if (!player.inventory.addItemStackToInventory(new ItemStack(
                    dev.almuddaththir.mex.registry.MexItems.MACHINE_UPGRADES.get(installed).get()))) {
                player.dropItem(new ItemStack(
                    dev.almuddaththir.mex.registry.MexItems.MACHINE_UPGRADES.get(installed).get()), false);
            }
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, SoundCategory.BLOCKS, 0.7F, 1.2F);
            return ActionResultType.CONSUME;
        }
        String existing = machine.getUpgradeId();
        if (upgrade.getId().equals(existing)) {
            return ActionResultType.PASS;
        }
        // Replacing a module returns the old one so nothing is ever lost.
        if (!existing.isEmpty()) {
            ItemStack removed = new ItemStack(
                dev.almuddaththir.mex.registry.MexItems.MACHINE_UPGRADES.get(existing).get());
            if (player == null || !player.inventory.addItemStackToInventory(removed)) {
                net.minecraft.inventory.InventoryHelper.spawnItemStack(world, pos.getX() + 0.5D,
                    pos.getY() + 1.0D, pos.getZ() + 0.5D, removed);
            }
        }
        machine.installUpgrade(upgrade.getId());
        context.getItem().shrink(1);
        if (player != null) {
            player.sendStatusMessage(new TranslationTextComponent(
                "message.mex.upgrade_installed",
                new TranslationTextComponent(upgrade.getTranslationKey())), true);
        }
        world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.6F, 1.4F);
        return ActionResultType.CONSUME;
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
