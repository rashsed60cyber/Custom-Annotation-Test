# 🧩 CampusBoot


CampusBoot shows that `@Component`, `@Value`, and `@GetMapping` aren't magic — they're just annotations that a framework reads at runtime using `java.lang.reflect`. This project implements four custom annotations and a small engine (an IoC container, a value injector, a validator, and a router) that together mimic what Spring Boot does under the hood.

**Author:**Md.Abu Bakor 
**Student ID:** IT24014
**Language:** Java 11+ (no external libraries)

🔗 [**Click here to view the repository**](https://github.com/rashsed60cyber/Custom-Annotation-Test/tree/main) <!-- TODO: replace with your real repo link -->

---

## 📖 Table of Contents

- [Overview](#-overview)
- [How It Works](#-how-it-works)
- [Annotations](#-annotations)
- [Project Structure](#-project-structure)
- [Full Source Code](#-full-source-code)
- [Running the Project](#-running-the-project)
- [Sample Output](#-sample-output)
- [Screenshot](#-screenshot)
- [Reflection Q&A](#-reflection-qa)
- [Author](#-author)

---

## 📌 Overview

Every real-world Spring project repeats the same boilerplate: creating objects by hand, reading config values, validating data, and wiring URLs to methods. Spring Boot hides all of this behind annotations like `@Component`, `@Value`, `@Min`/`@Max`, and `@GetMapping`.

CampusBoot re-implements that idea at a miniature scale, with four custom annotations and an engine that discovers and acts on them purely through **Java Reflection** (`Class`, `Field`, `Method`) — no external framework, no magic.

## ⚙️ How It Works

1. **Define** custom annotations with `@Target`, `@Retention(RUNTIME)`, and element defaults.
2. **Scan** a list of classes at startup; any class marked `@Component` gets instantiated and registered in a container (a tiny IoC container).
3. **Inject** configuration values into `@Value`-annotated fields, read from a `Map<String, String>` config source.
4. **Validate** `@Range`-annotated `int` fields against `min`/`max` bounds.
5. **Route** incoming "requests" (plain strings) to the right `@Route`-annotated method via reflection, and invoke it.

```mermaid
flowchart LR
    A[Class List] --> B["Container.scan()"]
    B --> C["@Component found?"]
    C -- Yes --> D[Instantiate + Register Bean]
    C -- No --> E[Skip]
    D --> F["Container.injectValues()"]
    F --> G["@Value fields set from config"]
    G --> H["Validator.validate()"]
    H --> I["Router.dispatch()"]
    I --> J["@Route method invoked"]
```

## 🏷️ Annotations

| Annotation | Applies to | Elements | Purpose |
|---|---|---|---|
| `@Component` | Class | `String value() default ""` | Marks a class to be created and managed by the container |
| `@Value` | Field | `String value()` | Injects a configuration value into the field |
| `@Range` | Field | `int min()`, `int max()`, `String message() default "Value out of range"` | Validates that an `int` field falls within `[min, max]` |
| `@Route` | Method | `String path()` | Maps a URL path to a method |

All four annotations use `@Retention(RetentionPolicy.RUNTIME)` — without it, none of CampusBoot's reflection-based logic would be able to see them at runtime (see the [Reflection Q&A](#-reflection-qa) below).

## 📂 Project Structure

```
IT24010_CampusBoot/
├── Component.java        # @Component annotation
├── Value.java             # @Value annotation
├── Range.java              # @Range annotation
├── Route.java               # @Route annotation
├── Container.java         # IoC container: scan() + injectValues() + getBean()
├── Validator.java           # Reads @Range fields and reports violations
├── Router.java                # Dispatches a path to the matching @Route method
├── GradeController.java      # Sample @Component with @Value fields and @Route methods
├── ReportPrinter.java          # Sample class with NO annotation (to prove @Component is required)
├── Student.java                  # Sample class with @Range-annotated fields
├── Main.java                       # Entry point — wires everything together
├── answers.txt                      # Written answers to the reflection questions
└── README.md                          # You are here
```

## 💻 Full Source Code

<details>
<summary><strong>Component.java</strong> — click to expand</summary>

```java
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a class to be created and managed by the Container.
 * Equivalent in spirit to Spring's @Component.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Component {
    String value() default "";
}
```
</details>

<details>
<summary><strong>Value.java</strong> — click to expand</summary>

```java
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injects a configuration value (looked up by key) into the annotated field.
 * Equivalent in spirit to Spring's @Value.
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Value {
    String value(); // the config key
}
```
</details>

<details>
<summary><strong>Range.java</strong> — click to expand</summary>

```java
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Validates that an int field's value lies within [min, max] (inclusive).
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Range {
    int min();
    int max();
    String message() default "Value out of range";
}
```
</details>

<details>
<summary><strong>Route.java</strong> — click to expand</summary>

```java
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Maps a URL path to the method it annotates.
 * Equivalent in spirit to Spring's @GetMapping.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Route {
    String path();
}
```
</details>

<details>
<summary><strong>Container.java</strong> — click to expand</summary>

```java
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
```
</details>

<details>
<summary><strong>Validator.java</strong> — click to expand</summary>

```java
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
```
</details>

<details>
<summary><strong>Router.java</strong> — click to expand</summary>

```java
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
```
</details>

<details>
<summary><strong>GradeController.java</strong> (starter code, unmodified) — click to expand</summary>

```java
@Component("gradeController")
public class GradeController {
    @Value("app.name")     private String appName;
    @Value("app.passMark") private int passMark;

    @Route("/hello")
    public String hello() { return "Welcome to " + appName; }

    @Route("/status")
    public String status() { return "Pass mark is " + passMark; }
}
```
</details>

<details>
<summary><strong>ReportPrinter.java</strong> (starter code, unmodified) — click to expand</summary>

```java
public class ReportPrinter { }
```
</details>

<details>
<summary><strong>Student.java</strong> (starter code, unmodified) — click to expand</summary>

```java
public class Student {
    @Range(min = 0, max = 100, message = "Score must be between 0 and 100")
    private int score;

    @Range(min = 1, max = 12)
    private int semester;

    public Student(int score, int semester) { this.score = score; this.semester = semester; }
}
```
</details>

<details>
<summary><strong>Main.java</strong> (starter code, unmodified) — click to expand</summary>

```java
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        Map<String,String> config = new HashMap<>();
        config.put("app.name", "CampusBoot");
        config.put("app.passMark", "40");

        Container container = new Container();
        container.scan(GradeController.class, ReportPrinter.class);
        container.injectValues(config);

        System.out.println("--- Validation ---");
        for (Student s : List.of(new Student(120, 5), new Student(85, 5), new Student(70, 15))) {
            List<String> errors = Validator.validate(s);
            if (errors.isEmpty()) System.out.println("OK");
            else errors.forEach(e -> System.out.println("VIOLATION: " + e));
        }

        System.out.println("--- Routing ---");
        for (String p : new String[]{"/hello", "/status", "/unknown"})
            System.out.println("[Router] " + p + " -> " + Router.dispatch(container, p));
    }
}
```
</details>

---

## ▶️ Running the Project

```bash
# 1. Compile every file
javac *.java

# 2. Run it
java Main
```

📎 [**Click here to download the full project (.zip)**](https://github.com/rashsed60cyber/Custom-Annotation-Test/tree/main) <!-- TODO: replace with your real release/zip link -->

## 🧪 Sample Output

```
[Container] Registered: gradeController (GradeController)
[Container] Skipped: ReportPrinter (no @Component)
[Container] Injected: app.name -> GradeController.appName
[Container] Injected: app.passMark -> GradeController.passMark
--- Validation ---
VIOLATION: score - Score must be between 0 and 100 (actual: 120)
OK
VIOLATION: semester - Value out of range (actual: 15)
--- Routing ---
[Router] /hello -> Welcome to CampusBoot
[Router] /status -> Pass mark is 40
[Router] /unknown -> 404 Not Found: /unknown
```


## 🤔 Reflection Q&A

**1. What would happen to your framework if you forgot `@Retention(RetentionPolicy.RUNTIME)`? Why?**

If the annotations were left at the default `RetentionPolicy.CLASS` (or set to `SOURCE`), they'd be stripped before or during class loading and simply wouldn't exist in memory when the program runs. Every reflective call — `isAnnotationPresent()`, `getAnnotation()`, etc. — would return `false`/`null` for all four annotations, even though the source looks correct. `scan()` would skip every class, `injectValues()` would never find a `@Value` field, `Validator.validate()` would report no violations even for invalid `Student`s, and `Router.dispatch()` would 404 every path. `RUNTIME` retention is required precisely because CampusBoot reads annotations *after* compilation, while the JVM is executing.

**2. Map each CampusBoot annotation to its Spring Boot equivalent, and name one thing real Spring does that this mini-framework does not.**

| CampusBoot | Spring Boot equivalent |
|---|---|
| `@Component` | `@Component` (and `@Service`, `@Repository`, `@Controller`) |
| `@Value` | `@Value` |
| `@Range` | Bean Validation's `@Min` / `@Max` (used via `@Valid`) |
| `@Route` | `@GetMapping` / `@RequestMapping` |

One thing real Spring does that CampusBoot does not: **dependency injection between beans**. Spring can automatically wire one `@Component` into another via `@Autowired`, resolving the whole object graph, bean scopes, and lifecycle callbacks (`@PostConstruct`, `@PreDestroy`). CampusBoot only creates isolated beans and never injects one bean into another.

**3. Why is `setAccessible(true)` both powerful and risky?**

It's powerful because it lets reflective code bypass Java's access checks and read/write fields (or invoke methods) that would otherwise be completely inaccessible — exactly what lets a generic framework inject into and validate private fields without the target class exposing getters/setters. It's risky for the same reason: it breaks encapsulation, letting code mutate internal state the class author never intended to expose, which can cause hard-to-trace bugs or violate invariants. It can also be restricted by the Java Platform Module System's strong encapsulation, so code depending on it is less portable across stricter runtime environments.

*(Full written answers are also available in [`answers.txt`](./answers.txt).)*

---

## 👤 Author

**MD.Abu Bakor**
Student ID: `IT24014`
Third-Year Computer Science Student

🔗 [**Click here to view more of my projects**](https://github.com/rashsed60cyber/Custom-Annotation-Test/tree/main) <!-- TODO: replace with your real GitHub profile link -->

---

<p align="center"><sub>Built as part of a Java Reflection & Custom Annotations assignment — CampusBoot, a miniature Spring Boot.</sub></p>
