import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Validates @Range-annotated int fields on an arbitrary object using reflection.
 */
public class Validator {

    public static List<String> validate(Object obj) {
        List<String> violations = new ArrayList<>();
        Class<?> clazz = obj.getClass();

        for (Field field : clazz.getDeclaredFields()) {
            if (field.isAnnotationPresent(Range.class)) {
                Range range = field.getAnnotation(Range.class);
                field.setAccessible(true);
                try {
                    int value = field.getInt(obj);
                    if (value < range.min() || value > range.max()) {
                        violations.add(field.getName() + " - " + range.message() + " (actual: " + value + ")");
                    }
                } catch (IllegalAccessException e) {
                    violations.add(field.getName() + " - unable to read field (" + e.getMessage() + ")");
                }
            }
        }
        return violations;
    }
}
