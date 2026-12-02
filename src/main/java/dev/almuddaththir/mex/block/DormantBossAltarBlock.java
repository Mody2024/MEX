package dev.almuddaththir.mex.block;

import dev.almuddaththir.mex.registry.MexCreatures;
import dev.almuddaththir.mex.registry.MexItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.state.BooleanProperty;
import net.minecraft.state.IntegerProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/** A sealed monument that can be awakened once with an Ancient Boss Seal. */
public class DormantBossAltarBlock extends Block {
    public static final IntegerProperty THEME = IntegerProperty.create("theme", 0, 8);
    public static final BooleanProperty AWAKENED = BooleanProperty.create("awakened");
    private static final String[] BOSSES = {
        "hollow_king", "ironbound_warden", "broodmother", "rootbound",
        "ashen_tyrant", "crystal_devourer", "drowned_sovereign", "rift_monarch", "the_first_smith"
    };

    public DormantBossAltarBlock() {
        super(Properties.create(Material.ROCK).hardnessAndResistance(4.0F, 6.0F)
            .setRequiresTool().harvestLevel(1).sound(net.minecraft.block.SoundType.STONE));
        this.setDefaultState(this.stateContainer.getBaseState().with(THEME, 0).with(AWAKENED, false));
    }

    @Override
    protected void fillStateContainer(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(THEME, AWAKENED);
    }

    @Override
    public ActionResultType onBlockActivated(BlockState state, World world, BlockPos pos,
            PlayerEntity player, Hand hand, BlockRayTraceResult hit) {
        if (state.get(AWAKENED)) {
            return ActionResultType.CONSUME;
        }
        ItemStack held = player.getHeldItem(hand);
        if (!player.isCreative() && !held.getItem().equals(MexItems.BOSS_SEAL.get())) {
            if (world.isRemote) {
                player.sendStatusMessage(new TranslationTextComponent("message.mex.boss_altar.need_seal"), true);
            }
            return ActionResultType.func_233537_a_(world.isRemote);
        }
        if (!world.isRemote) {
            int theme = state.get(THEME);
            String bossId = BOSSES[Math.max(0, Math.min(BOSSES.length - 1, theme))];
            if (!dev.almuddaththir.mex.MexConfig.COMMON.bossesEnabled.get()
                    || MexCreatures.spawn(bossId, world, pos.up()) == null) {
                return ActionResultType.FAIL;
            }
            world.setBlockState(pos, state.with(AWAKENED, true), 3);
            if (!player.isCreative()) {
                held.shrink(1);
            }
            world.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1.2F, 0.65F);
            player.sendMessage(new TranslationTextComponent("message.mex.boss_altar.awaken"),
                player.getUniqueID());
        }
        return ActionResultType.SUCCESS;
    }
}
