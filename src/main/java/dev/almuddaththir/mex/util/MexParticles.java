package dev.almuddaththir.mex.util;

import dev.almuddaththir.mex.MexConfig;
import net.minecraft.particles.IParticleData;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/**
 * Central particle helper for MEX gameplay effects.
 *
 * <p>All gameplay particles are spawned on the logical server, so every nearby player sees
 * the same effect and nothing depends on client-side state. The number of particles is
 * scaled by {@code particleDensity} in {@code mex-common.toml}, which lets a server owner
 * (or a player on a weak integrated GPU) turn the effects down or off entirely without
 * losing any gameplay information.</p>
 */
public final class MexParticles {
    private MexParticles() {
    }

    /** True when the common config allows particles at all. */
    public static boolean enabled() {
        return MexConfig.COMMON != null && MexConfig.COMMON.particleDensity.get() > 0.0D;
    }

    /** Scales a base particle count by the configured density (0 disables). */
    public static int scale(int base) {
        if (MexConfig.COMMON == null) {
            return base;
        }
        double density = MexConfig.COMMON.particleDensity.get();
        if (density <= 0.0D) {
            return 0;
        }
        return Math.max(1, (int) Math.round(base * density));
    }

    /** Releases {@code count} particles spread around a point. Server side only. */
    public static void burst(World world, double x, double y, double z,
                             IParticleData particle, int count, double spread, double speed) {
        if (!(world instanceof ServerWorld)) {
            return;
        }
        int amount = scale(count);
        if (amount <= 0) {
            return;
        }
        ((ServerWorld) world).spawnParticle(particle, x, y, z, amount,
            spread, spread, spread, speed);
    }

    /** Lays particles out in a horizontal ring - used for shockwaves and area telegraphs. */
    public static void ring(World world, double x, double y, double z,
                            IParticleData particle, int count, double radius) {
        if (!(world instanceof ServerWorld)) {
            return;
        }
        int amount = scale(count);
        if (amount <= 0) {
            return;
        }
        ServerWorld server = (ServerWorld) world;
        for (int i = 0; i < amount; i++) {
            double angle = (Math.PI * 2.0D * i) / amount;
            server.spawnParticle(particle,
                x + Math.cos(angle) * radius, y, z + Math.sin(angle) * radius,
                1, 0.06D, 0.06D, 0.06D, 0.0D);
        }
    }

    /** Draws a short trail of particles between two points (thrusts, beams, tethers). */
    public static void trail(World world, double x0, double y0, double z0,
                             double x1, double y1, double z1,
                             IParticleData particle, int count, double speed) {
        if (!(world instanceof ServerWorld)) {
            return;
        }
        int amount = scale(count);
        if (amount <= 0) {
            return;
        }
        ServerWorld server = (ServerWorld) world;
        for (int i = 0; i < amount; i++) {
            double t = (i + 0.5D) / amount;
            server.spawnParticle(particle,
                x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t,
                1, 0.02D, 0.02D, 0.02D, speed);
        }
    }
}
