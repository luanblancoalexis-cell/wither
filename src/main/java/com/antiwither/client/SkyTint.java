package com.antiwither.client;

import com.antiwither.AntiWitherEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Tiñe el cielo de morado oscuro mientras hay un Soul Charged Wither vivo cerca (sin lluvia). */
public final class SkyTint {
    public static float tint = 0.0F; // 0 = cielo normal, 1 = cielo del jefe

    public static void tick(Minecraft mc) {
        float target = 0.0F;
        if (mc.level != null && mc.player != null) {
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof AntiWitherEntity w && w.isAlive() && !w.isDeadOrDying() && w.distanceToSqr(mc.player) < 300.0 * 300.0) {
                    target = 1.0F;
                    break;
                }
            }
        } else {
            tint = 0.0F;
        }
        tint += (target - tint) * 0.03F; // transicion suave
    }

    public static Vec3 sky(Vec3 c) {
        return c.scale(1.0 - 0.4 * tint).lerp(new Vec3(0.20, 0.05, 0.38), tint * 0.85);
    }

    public static Vec3 clouds(Vec3 c) {
        return c.scale(1.0 - 0.5 * tint).lerp(new Vec3(0.15, 0.05, 0.25), tint * 0.85);
    }

    private SkyTint() {}
}
