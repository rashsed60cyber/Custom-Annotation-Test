import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * A tiny IoC container: scans classes for @Component, instantiates them
 * via their no-arg constructor, stores them by bean name, and can later
 * inject @Value-annotated fields from a config map.
 */
public class Container {

    private final Map<String, Object> beans = new HashMap<>();

    /**
     * For each class annotated with @Component, create an instance and
     * register it under its bean name. Classes without @Component are
     * skipped (printed, not stored).
     */
    public void scan(Class<?>... classes) {
        for (Class<?> clazz : classes) {
            if (clazz.isAnnotationPresent(Component.class)) {
                Component comp = clazz.getAnnotation(Component.class);
                String beanName = comp.value();
                if (beanName.isEmpty()) {
                    beanName = Character.toLowerCase(clazz.getSimpleName().charAt(0))
                            + clazz.getSimpleName().substring(1);
                }
                try {
                    Object instance = clazz.getDeclaredConstructor().newInstance();
                    beans.put(beanName, instance);
                    System.out.println("[Container] Registered: " + beanName + " (" + clazz.getSimpleName() + ")");
                } catch (ReflectiveOperationException e) {
                    System.out.println("[Container] Failed to instantiate " + clazz.getSimpleName() + ": " + e.getMessage());
                }
            } else {
                System.out.println("[Container] Skipped: " + clazz.getSimpleName() + " (no @Component)");
            }
        }
    }

    /**
     * For every registered bean, find fields annotated with @Value and set
     * them from the supplied config map. Supports String and int fields.
     */
    public void injectValues(Map<String, String> config) {
        for (Object bean : beans.values()) {
            Class<?> clazz = bean.getClass();
            for (Field field : clazz.getDeclaredFields()) {
                if (field.isAnnotationPresent(Value.class)) {
                    String key = field.getAnnotation(Value.class).value();
                    String rawValue = config.get(key);
                    if (rawValue == null) {
                        continue; // no config entry for this key
                    }
                    field.setAccessible(true);
                    try {
                        if (field.getType() == int.class || field.getType() == Integer.class) {
                            field.set(bean, Integer.parseInt(rawValue));
                        } else {
                            field.set(bean, rawValue);
                        }
                        System.out.println("[Container] Injected: " + key + " -> "
                                + clazz.getSimpleName() + "." + field.getName());
                    } catch (IllegalAccessException | NumberFormatException e) {
                        System.out.println("[Container] Failed to inject " + key + " into "
                                + clazz.getSimpleName() + "." + field.getName() + ": " + e.getMessage());
                    }
                }
            }
        }
    }

    public Object getBean(String name) {
        return beans.get(name);
    }

    /** Package-private accessor so Router can iterate over all beans. */
    Map<String, Object> getBeans() {
        return beans;
    }
}
