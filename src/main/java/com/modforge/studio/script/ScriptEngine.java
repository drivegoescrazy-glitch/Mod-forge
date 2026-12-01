package com.modforge.studio.script;

import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.Script;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal, deliberately locked-down JavaScript runtime (Mozilla Rhino).
 *
 * <p>Scripts run on the server thread with a wall-clock budget and a class shutter that denies every
 * Java class, so a script can only touch the objects the mod hands to it. This is a controlled
 * scripting sandbox, not a Java execution environment: arbitrary Java code is never run live.</p>
 */
public final class ScriptEngine {
    /** Wall-clock budget for a single script run. */
    public static final long BUDGET_MS = 400;
    private static final int INSTRUCTION_CHECK = 20_000;

    private static volatile boolean initialized;

    private ScriptEngine() {
    }

    /** Outcome of one script run. */
    public record Result(boolean ok, String output, String error, long millis) {
    }

    private static final class BudgetExceeded extends Error {
        BudgetExceeded() {
            super("Script exceeded its time budget");
        }
    }

    private static final ThreadLocal<long[]> DEADLINE = ThreadLocal.withInitial(() -> new long[]{Long.MAX_VALUE});

    private static final class SandboxFactory extends ContextFactory {
        @Override
        protected Context makeContext() {
            Context cx = super.makeContext();
            // Interpreted mode keeps the instruction observer (and therefore the budget) effective.
            cx.setOptimizationLevel(-1);
            cx.setLanguageVersion(Context.VERSION_ES6);
            cx.setInstructionObserverThreshold(INSTRUCTION_CHECK);
            cx.setMaximumInterpreterStackDepth(512);
            cx.setClassShutter(name -> false);
            return cx;
        }

        @Override
        protected void observeInstructionCount(Context cx, int instructionCount) {
            if (System.nanoTime() > DEADLINE.get()[0]) {
                throw new BudgetExceeded();
            }
        }
    }

    /** Rhino allows exactly one global factory per JVM; install ours on first use. */
    private static synchronized void ensureFactory() {
        if (initialized) {
            return;
        }
        initialized = true;
        try {
            ContextFactory.initGlobal(new SandboxFactory());
        } catch (IllegalStateException alreadySet) {
            // Another component installed a factory first; the per-context hardening below still applies.
        }
    }

    /**
     * Runs {@code source} with the given bindings available as global variables.
     * Bindings may be strings, numbers, booleans, maps or Java objects.
     */
    public static Result run(String source, Map<String, Object> bindings) {
        ensureFactory();
        long started = System.nanoTime();
        List<String> output = new ArrayList<>();
        Map<String, Object> vars = new LinkedHashMap<>(bindings);

        Context cx = Context.enter();
        DEADLINE.set(new long[]{started + BUDGET_MS * 1_000_000L});
        try {
            // The shutter itself is installed in SandboxFactory.makeContext; Rhino allows setting it
            // only once per context.
            Scriptable scope = cx.initStandardObjects();
            // Remove constructors that would otherwise expose Java reflection: getClass, forName...
            ScriptableObject.deleteProperty(scope, "Packages");
            ScriptableObject.deleteProperty(scope, "java");
            ScriptableObject.deleteProperty(scope, "javax");
            ScriptableObject.deleteProperty(scope, "org");
            ScriptableObject.deleteProperty(scope, "com");
            ScriptableObject.deleteProperty(scope, "edu");
            ScriptableObject.deleteProperty(scope, "net");

            BaseFunction logger = new BaseFunction() {
                @Override
                public Object call(Context callCx, Scriptable callScope, Scriptable thisObj, Object[] args) {
                    output.add(args.length > 0 ? Context.toString(args[0]) : "");
                    return Undefined.instance;
                }
            };
            ScriptableObject.putProperty(scope, "log", logger);

            for (Map.Entry<String, Object> entry : vars.entrySet()) {
                ScriptableObject.putProperty(scope, entry.getKey(), Context.javaToJS(entry.getValue(), scope));
            }

            Script compiled = cx.compileString(source, "modforge-script", 1, null);
            Object result = compiled.exec(cx, scope);
            if (result != null && !Context.getUndefinedValue().equals(result)) {
                String text = Context.toString(result);
                if (!text.isBlank() && !"undefined".equals(text)) {
                    output.add("=> " + text);
                }
            }
            long millis = (System.nanoTime() - started) / 1_000_000L;
            return new Result(true, String.join("\n", output), null, millis);
        } catch (BudgetExceeded e) {
            long millis = (System.nanoTime() - started) / 1_000_000L;
            return new Result(false, String.join("\n", output),
                    "Script stopped after " + millis + " ms: the " + BUDGET_MS + " ms budget was exceeded.", millis);
        } catch (Throwable t) {
            long millis = (System.nanoTime() - started) / 1_000_000L;
            String message = t.getMessage();
            if (message == null || message.isBlank()) {
                message = t.getClass().getName();
            }
            return new Result(false, String.join("\n", output), message, millis);
        } finally {
            DEADLINE.set(new long[]{Long.MAX_VALUE});
            Context.exit();
        }
    }

}
