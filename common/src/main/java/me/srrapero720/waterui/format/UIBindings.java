package me.srrapero720.waterui.format;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * Index of {@link UIVar} / {@link UIEvent} handler methods. Both annotations are kept at runtime, so a
 * class is read reflectively the first time a host of it is queried and cached from then on; no loader
 * scan is involved. Lookups walk a host's class and its superclasses, so a handler declared on a base
 * screen is found for any subclass instance.
 */
public final class UIBindings {
    // RESOLVED PER DECLARING CLASS: ANNOTATION VALUE -> Method
    private static final Map<Class<?>, Map<String, Method>> VAR_CACHE = new HashMap<>();
    private static final Map<Class<?>, Map<String, Method>> EVENT_CACHE = new HashMap<>();

    private UIBindings() {}

    /** The {@link UIVar} method for {@code name} on {@code host} or a superclass; null when none. */
    public static Method var(Class<?> host, String name) {
        return lookup(VAR_CACHE, true, host, name);
    }

    /** The {@link UIEvent} method for {@code name} on {@code host} or a superclass; null when none. */
    public static Method event(Class<?> host, String name) {
        return lookup(EVENT_CACHE, false, host, name);
    }

    private static Method lookup(Map<Class<?>, Map<String, Method>> cache, boolean vars, Class<?> host, String name) {
        // A HANDLER ON A BASE SCREEN MUST RESOLVE FOR A SUBCLASS INSTANCE, SO WALK UP TO Object
        for (Class<?> c = host; c != null && c != Object.class; c = c.getSuperclass()) {
            Method m = declared(cache, vars, c).get(name);
            if (m != null) return m;
        }
        return null;
    }

    // EVERY ANNOTATED METHOD DECLARED ON EXACTLY THIS CLASS, MADE ACCESSIBLE ONCE AND CACHED
    private static synchronized Map<String, Method> declared(Map<Class<?>, Map<String, Method>> cache, boolean vars, Class<?> clazz) {
        Map<String, Method> hit = cache.get(clazz);
        if (hit != null) return hit;

        Map<String, Method> out = new HashMap<>();
        for (Method m: clazz.getDeclaredMethods()) {
            final UIVar var = vars ? m.getAnnotation(UIVar.class) : null;
            final UIEvent event = vars ? null : m.getAnnotation(UIEvent.class);
            final String key = var != null ? var.value() : event != null ? event.value() : null;
            if (key == null) continue;
            m.setAccessible(true);
            out.put(key, m);
        }
        cache.put(clazz, out);
        return out;
    }
}
