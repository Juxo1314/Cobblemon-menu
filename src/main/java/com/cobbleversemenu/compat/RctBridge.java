package com.cobbleversemenu.compat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.MinecraftClient;

/**
 * Lee el progreso de Radical Cobbled Trainers (rctmod) por reflexion, sin depender de su API al compilar.
 * Si el mod no esta o cambia sus metodos, todo devuelve "desconocido" y el menu sigue funcionando.
 */
public final class RctBridge {
    private static final String CLS = "com.gitlab.srcmc.rctmod.api.data.sync.PlayerState";

    private RctBridge() {}

    private static Object state() {
        try {
            Class<?> c = Class.forName(CLS);
            for (Method m : c.getMethods()) {
                if (m.getName().equals("get") && Modifier.isStatic(m.getModifiers()) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isAssignableFrom(MinecraftClient.getInstance().player.getClass())) {
                    return m.invoke(null, MinecraftClient.getInstance().player);
                }
            }
        } catch (Throwable ignored) {
            // rctmod ausente
        }
        return null;
    }

    public static boolean present() {
        try {
            Class.forName(CLS);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Level cap actual segun RCT, o -1 si no se puede leer. */
    public static int levelCap() {
        Object s = state();
        if (s == null) return -1;
        try {
            Object r = s.getClass().getMethod("getLevelCap").invoke(s);
            return r instanceof Number n ? n.intValue() : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Ids de entrenadores derrotados (sin namespace). Vacio si no se puede leer. */
    public static Set<String> defeated() {
        Set<String> out = new HashSet<>();
        Object s = state();
        if (s == null) return out;
        try {
            Object r = s.getClass().getMethod("getDefeatedTrainerIds").invoke(s);
            if (r instanceof Collection<?> col) {
                for (Object o : col) {
                    String id = String.valueOf(o);
                    int i = id.indexOf(':');
                    out.add(i >= 0 ? id.substring(i + 1) : id);
                }
            }
        } catch (Throwable ignored) {
            // metodo no encontrado
        }
        return out;
    }
}
