package dev.almuddaththir.mex.block;

import java.util.function.Supplier;
import net.minecraft.block.Block;
import net.minecraft.block.OreBlock;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.common.ToolType;

/**
 * A MEX ore block. On break it grants a small amount of experience and drops the
 * registered MEX material item (silktouch keeps the block itself).
 */
public class MexOreBlock extends OreBlock {
    private final Supplier<Item> drop;

    public MexOreBlock(Supplier<Item> drop, int harvestLevel, float hardness) {
        super(Block.Properties.create(Material.ROCK)
            .setRequiresTool()
            .harvestLevel(harvestLevel)
            .harvestTool(ToolType.PICKAXE)
            .hardnessAndResistance(hardness, 3.0F)
            .sound(SoundType.STONE));
        this.drop = drop;
    }

    public Item getDropItem() {
        return drop.get();
    }

    @Override
    protected int getExperience(java.util.Random random) {
        return MathHelper.nextInt(random, 1, 3);
    }
}
