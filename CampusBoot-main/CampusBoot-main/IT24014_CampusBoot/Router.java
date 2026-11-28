import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Dispatches a request path to the first @Route-annotated, no-arg method
 * found among the container's beans whose path() matches.
 */
public class Router {

    public static String dispatch(Container container, String path) {
        for (Object bean : container.getBeans().values()) {
            for (Method method : bean.getClass().getDeclaredMethods()) {
                if (method.isAnnotationPresent(Route.class)) {
                    Route route = method.getAnnotation(Route.class);
                    if (route.path().equals(path)) {
                        try {
                            method.setAccessible(true);
                            Object result = method.invoke(bean);
                            return (String) result;
                        } catch (IllegalAccessException | InvocationTargetException e) {
                            return "500 Internal Error: " + path;
                        }
                    }
                }
            }
        }
        return "404 Not Found: " + path;
    }
}
