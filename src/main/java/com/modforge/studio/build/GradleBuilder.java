package com.modforge.studio.build;

import com.modforge.studio.ModForgeStudio;
import com.modforge.studio.core.ProjectStore;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Runs the generated project's own Gradle wrapper in a separate process and keeps its output for
 * the Build screen. Nothing here blocks the game thread.
 */
public final class GradleBuilder {
    private static final int MAX_LOG_LINES = 4000;
    private static final Map<String, BuildJob> JOBS = new ConcurrentHashMap<>();

    private GradleBuilder() {
    }

    public static BuildJob job(String projectName) {
        return JOBS.get(ProjectStore.slug(projectName));
    }

    public static BuildJob start(Path projectDir, String projectName) throws IOException {
        String key = ProjectStore.slug(projectName);
        BuildJob existing = JOBS.get(key);
        if (existing != null && existing.running()) {
            return existing;
        }

        BuildJob job = new BuildJob(projectName, projectDir);
        JOBS.put(key, job);

        List<String> command = new ArrayList<>();
        Path wrapper = projectDir.resolve(isWindows() ? "gradlew.bat" : "gradlew");
        if (Files.isRegularFile(wrapper)) {
            command.add(wrapper.toAbsolutePath().toString());
        } else {
            command.add(isWindows() ? "gradle.bat" : "gradle");
        }
        command.add("build");
        command.add("--no-daemon");
        command.add("--console=plain");
        command.add("--stacktrace");

        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(projectDir.toFile());
        builder.redirectErrorStream(true);
        builder.environment().putIfAbsent("JAVA_HOME", System.getProperty("java.home"));
        Process process = builder.start();
        job.process = process;
        job.append("$ " + String.join(" ", command));
        job.append("Working directory: " + projectDir);

        Thread reader = new Thread(() -> {
            try (BufferedReader in = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) {
                    job.append(line);
                }
            } catch (IOException e) {
                job.append("Log read failed: " + e.getMessage());
            }
            try {
                int code = process.waitFor();
                job.exitCode = code;
                if (!"CANCELED".equals(job.state)) {
                    job.state = code == 0 ? "SUCCESS" : "FAILED";
                }
                job.append(code == 0 ? "BUILD SUCCESSFUL" : "BUILD FAILED (exit " + code + ")");
                ModForgeStudio.LOG.info("Mod Forge build for {} finished: {}", projectName, job.state);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "ModForge-Gradle-" + key);
        reader.setDaemon(true);
        reader.start();
        return job;
    }

    public static BuildJob await(BuildJob job, long timeoutMillis) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (job.running() && System.currentTimeMillis() < deadline) {
            Thread.sleep(500L);
        }
        return job;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    public static int jarCount(Path projectDir) {
        Path libs = projectDir.resolve("build/libs");
        if (!Files.isDirectory(libs)) {
            return 0;
        }
        AtomicInteger count = new AtomicInteger();
        try (Stream<Path> stream = Files.list(libs)) {
            stream.filter(p -> p.getFileName().toString().endsWith(".jar"))
                    .forEach(p -> count.incrementAndGet());
        } catch (IOException e) {
            return 0;
        }
        return count.get();
    }

    /** One Gradle run, with a bounded ring of output lines and a cancel hook. */
    public static final class BuildJob {
        private final String project;
        private final Path directory;
        private final Deque<String> log = new ArrayDeque<>();
        private final long startedAt = System.currentTimeMillis();
        private volatile String state = "RUNNING";
        private volatile int exitCode = Integer.MIN_VALUE;
        private volatile Process process;

        BuildJob(String project, Path directory) {
            this.project = project;
            this.directory = directory;
        }

        public String project() {
            return project;
        }

        public Path directory() {
            return directory;
        }

        public String state() {
            return state;
        }

        public int exitCode() {
            return exitCode;
        }

        public long startedAt() {
            return startedAt;
        }

        public boolean running() {
            return "RUNNING".equals(state);
        }

        public List<String> log() {
            synchronized (log) {
                return new ArrayList<>(log);
            }
        }

        public void cancel() {
            Process p = process;
            if (p != null && p.isAlive()) {
                p.destroy();
                state = "CANCELED";
            }
        }

        private void append(String line) {
            synchronized (log) {
                log.addLast(line);
                while (log.size() > MAX_LOG_LINES) {
                    log.removeFirst();
                }
            }
        }
    }
}
