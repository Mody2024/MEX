package dev.almuddaththir.mex.item;

import dev.almuddaththir.mex.compat.LootrGuard;
import dev.almuddaththir.mex.entity.VaultlingEntity;
import dev.almuddaththir.mex.machine.TileVaultStation;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

/**
 * Links containers to a Vault Station.
 *
 * <p>Controls, all reported in chat:</p>
 * <ul>
 *   <li>Right click a Vault Station: select it as the target (claims it if unowned).</li>
 *   <li>Right click a container with a station selected: link it.</li>
 *   <li>Sneak + right click a linked container: unlink it.</li>
 *   <li>Sneak + right click the station: clear all of its links.</li>
 *   <li>Sneak + right click in the air: toggle route mode. In route mode a container click
 *       sets that link's filter from the item in the other hand (empty hand clears it), so a
 *       station can send copper to one chest and weapons to another.</li>
 * </ul>
 *
 * <p>Linking is always explicit: the item never scans for nearby inventories and never
 * force-loads a chunk. A container in an unloaded chunk fails with a clear message rather than
 * silently doing nothing. Per-player loot containers are refused (see {@link LootrGuard}).</p>
 */
public final class VaultLinkerItem extends Item {
    private static final String KEY = "VaultStation";
    private static final String MODE = "RouteMode";

    public VaultLinkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public ActionResultType onItemUse(ItemUseContext context) {
        World world = context.getWorld();
        PlayerEntity player = context.getPlayer();
        if (player == null) {
            return ActionResultType.PASS;
        }
        if (world.isRemote) {
            return ActionResultType.SUCCESS;
        }
        BlockPos target = context.getPos();
        ItemStack held = context.getItem();
        TileEntity tile = world.getTileEntity(target);

        if (tile instanceof TileVaultStation) {
            return selectStation((TileVaultStation) tile, target, held, player);
        }

        BlockPos stationPos = readStation(held);
        if (stationPos == null) {
            message(player, "message.mex.vault_linker.select_first", TextFormatting.RED);
            return ActionResultType.FAIL;
        }
        if (!world.isBlockLoaded(stationPos)) {
            // The station's chunk is not loaded: refuse instead of pretending to link.
            message(player, "message.mex.vault_linker.station_missing", TextFormatting.RED);
            return ActionResultType.FAIL;
        }
        TileEntity stationTile = world.getTileEntity(stationPos);
        if (!(stationTile instanceof TileVaultStation)) {
            message(player, "message.mex.vault_linker.station_missing", TextFormatting.RED);
            return ActionResultType.FAIL;
        }
        TileVaultStation station = (TileVaultStation) stationTile;
        if (!station.isOwner(player)) {
            message(player, "message.mex.vault_station.not_owner", TextFormatting.RED);
            return ActionResultType.FAIL;
        }

        if (isRouteMode(held)) {
            TileVaultStation.RouteRule rule = station.getRule(target);
            if (rule == null) {
                message(player, "message.mex.vault_linker.not_linked", TextFormatting.YELLOW);
                return ActionResultType.FAIL;
            }
            ItemStack sample = player.getHeldItemOffhand();
            String filter = sample.isEmpty() ? "" : VaultlingEntity.idOf(sample);
            rule.filter = filter;
            station.setRule(target, rule);
            if (filter.isEmpty()) {
                message(player, "message.mex.vault_linker.unfiltered", TextFormatting.GRAY);
            } else {
                player.sendMessage(new TranslationTextComponent(
                    "message.mex.vault_linker.filtered", new TranslationTextComponent(
                        sample.getTranslationKey())).mergeStyle(TextFormatting.AQUA),
                    player.getUniqueID());
            }
            return ActionResultType.SUCCESS;
        }

        if (player.isSneaking()) {
            boolean unlinked = station.unlink(target, player);
            message(player, unlinked ? "message.mex.vault_linker.unlinked"
                : "message.mex.vault_linker.not_linked",
                unlinked ? TextFormatting.GRAY : TextFormatting.YELLOW);
            return unlinked ? ActionResultType.SUCCESS : ActionResultType.FAIL;
        }

        if (!world.isBlockLoaded(target)) {
            message(player, "message.mex.vault_linker.not_loaded", TextFormatting.RED);
            return ActionResultType.FAIL;
        }
        if (tile != null && LootrGuard.isPersonalLootInventory(tile)) {
            message(player, LootrGuard.REFUSAL_KEY, TextFormatting.RED);
            return ActionResultType.FAIL;
        }
        LazyOptional<IItemHandler> handler = tile == null ? LazyOptional.empty()
            : tile.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, null);
        if (!handler.isPresent()) {
            message(player, "message.mex.vault_linker.no_inventory", TextFormatting.RED);
            return ActionResultType.FAIL;
        }

        boolean linked = station.link(target, player);
        if (!linked) {
            message(player, "message.mex.vault_linker.link_failed", TextFormatting.RED);
            return ActionResultType.FAIL;
        }
        message(player, "message.mex.vault_linker.linked", TextFormatting.GREEN);
        return ActionResultType.SUCCESS;
    }

    private ActionResultType selectStation(TileVaultStation station, BlockPos target,
                                           ItemStack held, PlayerEntity player) {
        if (!station.claim(player)) {
            message(player, "message.mex.vault_station.not_owner", TextFormatting.RED);
            return ActionResultType.FAIL;
        }
        CompoundNBT selected = new CompoundNBT();
        selected.putInt("X", target.getX());
        selected.putInt("Y", target.getY());
        selected.putInt("Z", target.getZ());
        held.getOrCreateTag().put(KEY, selected);
        message(player, "message.mex.vault_station.selected", TextFormatting.AQUA);
        return ActionResultType.SUCCESS;
    }

    /** Toggles link mode / route mode. */
    @Override
    public net.minecraft.util.ActionResult<ItemStack> onItemRightClick(World world, PlayerEntity player,
                                                                      net.minecraft.util.Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!player.isSneaking()) {
            return super.onItemRightClick(world, player, hand);
        }
        if (world.isRemote) {
            return net.minecraft.util.ActionResult.resultConsume(stack);
        }
        boolean route = !isRouteMode(stack);
        stack.getOrCreateTag().putBoolean(MODE, route);
        message(player, route ? "message.mex.vault_linker.route_on"
            : "message.mex.vault_linker.route_off", TextFormatting.AQUA);
        return net.minecraft.util.ActionResult.resultConsume(stack);
    }

    private static boolean isRouteMode(ItemStack stack) {
        CompoundNBT tag = stack.getTag();
        return tag != null && tag.getBoolean(MODE);
    }

    @Nullable
    private static BlockPos readStation(ItemStack stack) {
        CompoundNBT root = stack.getTag();
        if (root == null || !root.contains(KEY)) {
            return null;
        }
        CompoundNBT tag = root.getCompound(KEY);
        return new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"));
    }

    private static void message(PlayerEntity player, String key, TextFormatting colour) {
        player.sendMessage(new TranslationTextComponent(key).mergeStyle(colour),
            player.getUniqueID());
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
                               List<ITextComponent> tooltip, ITooltipFlag flag) {
        tooltip.add(new TranslationTextComponent("tooltip.mex.vault_linker")
            .mergeStyle(TextFormatting.GRAY));
        BlockPos station = readStation(stack);
        if (station != null) {
            tooltip.add(new TranslationTextComponent("tooltip.mex.vault_linker_selected",
                station.getX(), station.getY(), station.getZ()).mergeStyle(TextFormatting.AQUA));
        } else {
            tooltip.add(new TranslationTextComponent("tooltip.mex.vault_linker_no_selection")
                .mergeStyle(TextFormatting.DARK_GRAY));
        }
        tooltip.add(new TranslationTextComponent(isRouteMode(stack)
            ? "tooltip.mex.vault_linker_help_route" : "tooltip.mex.vault_linker_help")
            .mergeStyle(TextFormatting.DARK_GRAY));
    }
}
