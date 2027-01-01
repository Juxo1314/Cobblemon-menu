package com.cobbleversemenu.compat;

import java.lang.reflect.Field;

/** Acceso por reflexion a los eventos de Cobblemon (campo estatico, campo del INSTANCE o getter de Kotlin). */
public final class CobblemonHooks {
    private CobblemonHooks() {}

    public static Object event(String name) throws Exception {
        Class<?> evs = Class.forName("com.cobblemon.mod.common.api.events.CobblemonEvents");
        try {
            Field f = evs.getField(name);
            return f.get(null);
        } catch (NoSuchFieldException ignored) {
            // sigue con las otras formas
        }
        Object inst = null;
        try {
            inst = evs.getField("INSTANCE").get(null);
        } catch (NoSuchFieldException ignored) {
            // sin INSTANCE
        }
        for (Field f : evs.getDeclaredFields()) {
            if (f.getName().equals(name)) {
                f.setAccessible(true);
                return f.get(inst);
            }
        }
        return evs.getMethod("get" + name).invoke(inst);
    }
}
