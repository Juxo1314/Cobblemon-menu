package com.cobbleversemenu.compat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.player.PlayerEntity;

/** Progreso de RCT leido en el servidor (sin clases de cliente). Devuelve null si no se puede leer. */
public final class RctServer {
    private static final String CLS = "com.gitlab.srcmc.rctmod.api.data.sync.PlayerState";

    private RctServer() {}

    private static Set<String> ids(Object state) throws Exception {
        Object r = state.getClass().getMethod("getDefeatedTrainerIds").invoke(state);
        Set<String> out = new HashSet<>();
        if (r instanceof Collection<?> col) {
            for (Object o : col) {
                String id = String.valueOf(o);
                int i = id.indexOf(':');
                out.add(i >= 0 ? id.substring(i + 1) : id);
            }
        }
        return out;
    }

    /** Entrenadores derrotados por el jugador (sin namespace), o null si RCT no esta o no se pudo leer. */
    public static Set<String> defeated(PlayerEntity p) {
        try {
            Class<?> c = Class.forName(CLS);
            for (Method m : c.getMethods()) {
                if (m.getName().equals("get") && Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isAssignableFrom(p.getClass())) {
                    Object st = m.invoke(null, p);
                    if (st != null) return ids(st);
                }
            }
        } catch (Throwable ignored) {
            // probar la otra via
        }
        try {
            Object mod = Class.forName("com.gitlab.srcmc.rctmod.api.RCTMod").getMethod("getInstance").invoke(null);
            Object tm = mod.getClass().getMethod("getTrainerManager").invoke(mod);
            for (Method m : tm.getClass().getMethods()) {
                if (m.getName().equals("getData") && m.getParameterCount() == 1 && m.getParameterTypes()[0].isAssignableFrom(p.getClass())) {
                    Object data = m.invoke(tm, p);
                    if (data != null) return ids(data);
                }
            }
        } catch (Throwable ignored) {
            // RCT ausente o cambio de API
        }
        return null;
    }
}
