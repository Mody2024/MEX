package dev.almuddaththir.mex.machine;

import dev.almuddaththir.mex.block.MexMachineBlock;
import dev.almuddaththir.mex.registry.MexBlocks;
import dev.almuddaththir.mex.registry.MexTiles;
import dev.almuddaththir.mex.util.MexParticles;
import javax.annotation.Nullable;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

/**
 * Combat Testing Dummy: a functional damage meter.
 *
 * <p>A MEX weapon struck against the dummy is resolved server-side through the same damage
 * roll as a real hit; the dummy records damage per hit, the best hit, crits and DPS over a
 * sliding window, and shows the numbers on the striker's action bar. Right click repeats
 * the readout, sneak + right click resets it. Nothing here can be farmed: mastery trickles
 * in at one point per dummy hit.</p>
 */
public final class TileDummy extends TileEntity implements ITickableTileEntity {
    /** Length of the DPS window in ticks (five seconds of continuous striking). */
    private static final int WINDOW_TICKS = 100;
    /** How long the dummy's lit texture and glow stay on after a hit. */
    private static final int DISPLAY_TICKS = 40;

    private float lastHit;
    private float peakHit;
    private float accumulated;
    private int hits;
    private int crits;
    private int windowTicks;
    private int displayTicks;
    private String setName = "";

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
                crits = 0;
            }
        }
        if (displayTicks > 0) {
            displayTicks--;
            if (displayTicks == 0) {
                MexMachineBlock.setLit(world, pos, false);
            }
        }
    }

    /**
     * Finds the dummy the player is facing, if any. The dummy's block centre must lie inside
     * the forward cone the weapon uses for entities, be within reach and be the first thing
     * the look ray hits, so a dummy cannot be struck through a wall.
     *
     * @param reach  weapon reach in blocks (already charge-extended)
     * @param minDot cosine of the half-angle of the strike cone
     * @return the closest qualifying dummy, or {@code null}
     */
    @Nullable
    public static TileDummy findInCone(PlayerEntity player, double reach, float minDot) {
        World world = player.world;
        if (world == null) {
            return null;
        }
        Vector3d eyes = player.getEyePosition(1.0F);
        Vector3d look = player.getLookVec();
        double lookLen = Math.sqrt(look.x * look.x + look.z * look.z);
        if (lookLen < 1.0E-3D) {
            return null;
        }
        double lookX = look.x / lookLen;
        double lookZ = look.z / lookLen;
        int radius = MathHelper.ceil(reach) + 1;
        BlockPos eyeBlock = new BlockPos(eyes);
        TileDummy best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.getAllInBoxMutable(eyeBlock.add(-radius, -radius, -radius),
                eyeBlock.add(radius, radius, radius))) {
            if (pos.getY() < 0 || pos.getY() > 255) {
                continue;
            }
            BlockState state = world.getBlockState(pos);
            if (state.getBlock() != MexBlocks.DUMMY.get()) {
                continue;
            }
            TileEntity tile = world.getTileEntity(pos);
            if (!(tile instanceof TileDummy)) {
                continue;
            }
            Vector3d centre = new Vector3d(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
            double dx = centre.x - eyes.x;
            double dy = centre.y - eyes.y;
            double dz = centre.z - eyes.z;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            // The block centre can be up to half a diagonal further than the surface.
            if (distance > reach + 0.9D || Math.abs(dy) > 2.5D) {
                continue;
            }
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            double dot = horizontal < 0.75D ? 1.0D : (dx * lookX + dz * lookZ) / horizontal;
            if (dot < minDot) {
                continue;
            }
            RayTraceResult trace = world.rayTraceBlocks(new RayTraceContext(eyes, centre,
                RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, player));
            if (trace.getType() == RayTraceResult.Type.BLOCK
                && !((net.minecraft.util.math.BlockRayTraceResult) trace).getPos().equals(pos)) {
                continue;
            }
            if (distance < bestDistance) {
                best = (TileDummy) tile;
                bestDistance = distance;
            }
        }
        return best;
    }

    /**
     * Cosine between the player's horizontal look vector and the direction to a block, so
     * the dummy path can use the same precision-hit rule as a real target.
     */
    public static double aimDot(PlayerEntity player, BlockPos target) {
        Vector3d eyes = player.getEyePosition(1.0F);
        Vector3d look = player.getLookVec();
        double dx = target.getX() + 0.5D - eyes.x;
        double dz = target.getZ() + 0.5D - eyes.z;
        double horizontal = Math.max(1.0E-3D, Math.sqrt(dx * dx + dz * dz));
        double lookLen = Math.max(1.0E-3D, Math.sqrt(look.x * look.x + look.z * look.z));
        return (dx * look.x + dz * look.z) / (horizontal * lookLen);
    }

    /**
     * Records one resolved strike against this dummy and reports it to the striker.
     *
     * @param damage damage after the weapon's full roll (charge, momentum, crit, mastery)
     * @param critical whether the roll was a critical hit
     */
    public void recordStrike(PlayerEntity attacker, ItemStack weapon, float damage, boolean critical) {
        if (world == null || world.isRemote) {
            return;
        }
        lastHit = damage;
        peakHit = Math.max(peakHit, damage);
        accumulated += damage;
        hits++;
        if (critical) {
            crits++;
        }
        windowTicks = WINDOW_TICKS;
        setName = weapon.isEmpty() ? "fists"
            : weapon.getItem().getRegistryName() == null
                ? "unknown"
                : weapon.getItem().getRegistryName().getPath();
        if (displayTicks <= 0) {
            displayTicks = DISPLAY_TICKS;
            MexMachineBlock.setLit(world, pos, true);
        }
        world.playSound(null, pos, SoundEvents.ENTITY_ARMOR_STAND_HIT,
            SoundCategory.BLOCKS, 0.8F, 0.9F + world.rand.nextFloat() * 0.2F);
        MexParticles.burst(world, pos.getX() + 0.5D, pos.getY() + 0.9D, pos.getZ() + 0.5D,
            critical ? ParticleTypes.CRIT : ParticleTypes.POOF, critical ? 10 : 4, 0.35D, 0.14D);
        attacker.sendStatusMessage(describe(), true);
        markDirty();
    }

    /** Clears the meter (sneak + right click). */
    public void reset() {
        lastHit = 0.0F;
        peakHit = 0.0F;
        accumulated = 0.0F;
        hits = 0;
        crits = 0;
        windowTicks = 0;
        setName = "";
        markDirty();
    }

    public float getLastHit() {
        return lastHit;
    }

    public float getPeakHit() {
        return peakHit;
    }

    /** Damage per second over the sliding window, zero once the window has lapsed. */
    public float getDps() {
        return windowTicks <= 0 ? 0.0F : accumulated / Math.max(0.5F, (WINDOW_TICKS - windowTicks) / 20.0F);
    }

    public int getHits() {
        return hits;
    }

    public int getCrits() {
        return crits;
    }

    public String getLastSetName() {
        return setName;
    }

    /** Action-bar readout: last hit, DPS, hits, best hit and the weapon used. */
    public ITextComponent describe() {
        return new TranslationTextComponent("machine.mex.dummy.readout",
            String.format("%.1f", lastHit), String.format("%.1f", getDps()), hits,
            String.format("%.1f", peakHit), setName.isEmpty() ? "-" : setName);
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(pos).grow(1.0D);
    }

    @Override
    public CompoundNBT write(CompoundNBT compound) {
        super.write(compound);
        compound.putFloat("LastHit", lastHit);
        compound.putFloat("PeakHit", peakHit);
        compound.putFloat("Accumulated", accumulated);
        compound.putInt("Hits", hits);
        compound.putInt("Crits", crits);
        compound.putInt("Window", windowTicks);
        compound.putString("Set", setName);
        return compound;
    }

    @Override
    public void read(BlockState state, CompoundNBT compound) {
        super.read(state, compound);
        lastHit = compound.getFloat("LastHit");
        peakHit = compound.getFloat("PeakHit");
        accumulated = compound.getFloat("Accumulated");
        hits = compound.getInt("Hits");
        crits = compound.getInt("Crits");
        windowTicks = compound.getInt("Window");
        setName = compound.getString("Set");
    }
}
