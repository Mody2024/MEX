package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.registry.MexTiles;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;


/**
 * Combat Testing Dummy: a functional damage meter.
 *
 * <p>A MEX weapon struck against the dummy is resolved server-side; the dummy records
 * damage per hit, accumulates DPS over a sliding window, and displays the numbers to
 * the player. This is the progression harness for balancing weapon families.</p>
 */
public final class TileDummy extends TileEntity implements ITickableTileEntity {
    private float lastHit;
    private float accumulated;
    private int hits;
    private int windowTicks;
    private String setName = "";
    private int displayTicks;

    public TileDummy() {
        super(MexTiles.DUMMY.get());
    }

    @Override
    public void tick() {
        if (world == null || world.isRemote) {
            return;
        }
        if (windowTicks > 0) {
            windowTicks--;
            if (windowTicks == 0) {
                accumulated = 0.0F;
                hits = 0;
            }
        }
        if (displayTicks > 0) {
            displayTicks--;
            if (displayTicks == 0) {
                dev.almuddaththir.mex.block.MexMachineBlock.setLit(world, pos, false);
            }
        }
    }

    /**
     * Called by the weapon hook when a hit lands on the dummy's bounding box.
     *
     * @return the recorded damage after MEX armor rules
     */
    public float recordHit(PlayerEntity attacker, float rawDamage) {
        if (world == null) {
            return 0.0F;
        }
        float damage = rawDamage;
        hits++;
        accumulated += damage;
        lastHit = damage;
        windowTicks = 100;
        setName = attacker.getHeldItemMainhand().isEmpty() ? "fists"
            : attacker.getHeldItemMainhand().getItem().getRegistryName() == null
                ? "unknown"
                : attacker.getHeldItemMainhand().getItem().getRegistryName().getPath();
        if (displayTicks <= 0) {
            displayTicks = 40;
            dev.almuddaththir.mex.block.MexMachineBlock.setLit(world, pos, true);
        }
        world.playSound(null, pos, SoundEvents.ENTITY_ARMOR_STAND_HIT,
            SoundCategory.BLOCKS, 0.8F, 0.9F + world.rand.nextFloat() * 0.2F);
        markDirty();
        return damage;
    }

    public float getLastHit() {
        return lastHit;
    }

    public float getDps() {
        return windowTicks <= 0 ? 0.0F : accumulated / Math.max(1.0F, (100 - windowTicks) / 20.0F);
    }

    public int getHits() {
        return hits;
    }

    public String getLastSetName() {
        return setName;
    }

    public ITextComponent describe() {
        return new TranslationTextComponent("machine.mex.dummy.readout",
            String.format("%.1f", lastHit), String.format("%.1f", getDps()), hits, setName);
    }

    /**
     * Routing hook: a MEX strike resolved inside this block's space is diverted into the
     * meter instead of hurting the target, so the dummy never dies and readouts are exact.
     *
     * @return the original damage if no dummy is in range, otherwise 0
     */
    public static float intercept(LivingEntity target, float damage) {
        if (target.world == null || target.world.isRemote) {
            return damage;
        }
        net.minecraft.util.math.BlockPos base = target.getPosition();
        for (net.minecraft.util.math.BlockPos pos : net.minecraft.util.math.BlockPos.getAllInBoxMutable(
            base.add(-2, -1, -2), base.add(2, 2, 2))) {
            net.minecraft.tileentity.TileEntity tile = target.world.getTileEntity(pos);
            if (tile instanceof TileDummy && target.getBoundingBox().intersects(
                ((TileDummy) tile).getRenderBoundingBox())) {
                TileDummy dummy = (TileDummy) tile;
                if (target instanceof PlayerEntity) {
                    dummy.recordHit((PlayerEntity) target, damage);
                }
                return 0.0F;
            }
        }
        return damage;
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(pos).grow(1.0D);
    }

    @Override
    public CompoundNBT write(CompoundNBT compound) {
        super.write(compound);
        compound.putFloat("LastHit", lastHit);
        compound.putFloat("Accumulated", accumulated);
        compound.putInt("Hits", hits);
        compound.putInt("Window", windowTicks);
        compound.putString("Set", setName);
        return compound;
    }

    @Override
    public void read(BlockState state, CompoundNBT compound) {
        super.read(state, compound);
        lastHit = compound.getFloat("LastHit");
        accumulated = compound.getFloat("Accumulated");
        hits = compound.getInt("Hits");
        windowTicks = compound.getInt("Window");
        setName = compound.getString("Set");
    }

}
