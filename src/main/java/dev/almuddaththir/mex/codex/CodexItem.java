package dev.almuddaththir.mex.codex;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * The MEX Codex book. Right clicking opens the discovery UI and prints a progress
 * summary in chat so the item is useful even before the GUI is finished.
 */
public class CodexItem extends Item {
    public CodexItem(Properties properties) {
        super(properties);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) {
            // Ask the server for a fresh snapshot every time the book is opened, then show
            // the cached copy immediately so the UI never waits on a round trip.
            dev.almuddaththir.mex.net.MexNetwork.CHANNEL.sendToServer(
                new dev.almuddaththir.mex.net.CodexRequestMessage());
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                dev.almuddaththir.mex.client.codex.CodexScreenOpener.open());
            return ActionResult.resultConsume(stack);
        }
        CodexProgress progress = CodexProgress.get(player);
        player.sendMessage(new TranslationTextComponent("message.mex.codex.progress",
            progress.getUnlocked().size(), CodexRegistry.size(),
            new TranslationTextComponent("message.mex.codex.percent",
                progress.percentComplete())).mergeStyle(TextFormatting.GOLD), player.getUniqueID());
        player.playSound(SoundEvents.ITEM_BOOK_PAGE_TURN, 0.8F, 1.0F);
        return ActionResult.resultConsume(stack);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<ITextComponent> tooltip,
                               ITooltipFlag flag) {
        tooltip.add(new TranslationTextComponent("tooltip.mex.codex").mergeStyle(TextFormatting.GRAY));
        super.addInformation(stack, world, tooltip, flag);
    }
}
