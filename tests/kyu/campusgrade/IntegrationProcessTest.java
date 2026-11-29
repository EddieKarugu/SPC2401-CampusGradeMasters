package kyu.campusgrade;

import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public final class IntegrationProcessTest {
    private static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    private static final String CLASSPATH = System.getProperty("java.class.path");

    private IntegrationProcessTest() {}

    public static void main(String[] args) throws Exception {
        int port = availablePort();
        Path evidence = Path.of("evidence", "integration");
        Files.createDirectories(evidence);
        Path registryLog = evidence.resolve("registry.log");
        Path serverLog = evidence.resolve("server.log");
        Path studentLog = evidence.resolve("student.log");
        Path offlineLog = evidence.resolve("offline-student.log");
        Path lecturerLog = evidence.resolve("lecturer.log");
        Path delayedServerLog = evidence.resolve("delayed-server.log");
        Path failureProbeLog = evidence.resolve("failure-probe.log");
        for (Path log : List.of(
                registryLog, serverLog, studentLog, offlineLog, lecturerLog, delayedServerLog, failureProbeLog)) {
            Files.deleteIfExists(log);
        }
        Process registry = null;
        Process server = null;
        Process student = null;
        Process offlineStudent = null;
        Process delayedServer = null;
        Process failureProbe = null;

        try {
            registry = start("kyu.campusgrade.app.RegistryMain", port, registryLog);
            waitForText(registryLog, "REGISTRY_READY", registry, Duration.ofSeconds(10));
            server = start("kyu.campusgrade.app.ServerMain", port, serverLog);
            waitForText(serverLog, "SERVICE_BOUND", server, Duration.ofSeconds(10));

            student = start("kyu.campusgrade.student.StudentClient", port, studentLog,
                    "KYU001", "SPC2401", "60000", "20000");
            waitForText(studentLog, "STUDENT_SUBSCRIBED", student, Duration.ofSeconds(10));
            runClient(port, lecturerLog, "submit", "KYU001", "SPC2401", "78", "integration-request-1");
            runClient(port, lecturerLog, "get", "KYU001", "SPC2401");
            runClient(port, lecturerLog, "publish", "SPC2401");
            waitForText(studentLog, "MARK_PUBLISHED", student, Duration.ofSeconds(10));
            if (!Files.readString(lecturerLog).contains("MARK student=KYU001 unit=SPC2401 value=78")) {
                throw new AssertionError("Lecturer client did not read back the submitted mark");
            }

            offlineStudent = start("kyu.campusgrade.student.StudentClient", port, offlineLog,
                    "KYU-OFFLINE", "SPC2401", "60000", "60000");
            waitForText(offlineLog, "STUDENT_SUBSCRIBED", offlineStudent, Duration.ofSeconds(10));
            offlineStudent.destroyForcibly();
            offlineStudent.waitFor(5, TimeUnit.SECONDS);
            runClient(port, lecturerLog, "publish", "SPC2401");
            waitForText(serverLog, "CALLBACK_FAILED student=KYU-OFFLINE", server, Duration.ofSeconds(10));
            waitForText(serverLog, "CALLBACK_OK student=KYU001", server, Duration.ofSeconds(10));

            stop(server);
            server = null;
            delayedServer = startDelayedServer(port, delayedServerLog);
            waitForText(delayedServerLog, "SERVICE_BOUND", delayedServer, Duration.ofSeconds(10));
            failureProbe = start("kyu.campusgrade.FailureProbeClient", port, failureProbeLog);
            waitForText(failureProbeLog, "FAILURE_PROBE_STARTED", failureProbe, Duration.ofSeconds(10));
            Thread.sleep(100);
            delayedServer.destroyForcibly();
            delayedServer.waitFor(5, TimeUnit.SECONDS);
            waitForText(failureProbeLog, "FAILURE_PROBE_REMOTE_EXCEPTION", failureProbe,
                    Duration.ofSeconds(10));
            if (!Files.readString(failureProbeLog).contains("REMOTE_CALL_FAILURE")) {
                throw new AssertionError("Timed RMI failure was not logged");
            }
            if (!failureProbe.waitFor(5, TimeUnit.SECONDS) || failureProbe.exitValue() != 0) {
                throw new AssertionError("Failure probe did not exit after reporting the remote exception");
            }
            System.out.printf("INTEGRATION_TEST_PASS registry=separate-process server=separate-process "
                    + "student=separate-process lecturer=separate-process offline-listener=removed "
                    + "server-stopped-mid-call=remote-exception-logged%n");
        } finally {
            stop(student);
            stop(offlineStudent);
            stop(failureProbe);
            stop(delayedServer);
            stop(server);
            stop(registry);
        }
    }

    private static Process start(String className, int port, Path log, String... args) throws IOException {
        List<String> command = new java.util.ArrayList<>();
        command.add(JAVA);
        command.add("-cp");
        command.add(CLASSPATH);
        command.add(className);
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile());
        configure(builder, port);
        if (className.equals("kyu.campusgrade.FailureProbeClient")) {
            builder.environment().put("KYU_CALL_TIMEOUT_MS", "600");
            builder.environment().put("KYU_MAX_ATTEMPTS", "2");
        }
        return builder.start();
    }

    private static void runClient(int port, Path log, String... args) throws Exception {
        List<String> command = new java.util.ArrayList<>();
        command.add(JAVA);
        command.add("-cp");
        command.add(CLASSPATH);
        command.add("kyu.campusgrade.lecturer.LecturerClient");
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()));
        configure(builder, port);
        Process process = builder.start();
        if (!process.waitFor(15, TimeUnit.SECONDS) || process.exitValue() != 0) {
            throw new AssertionError("Lecturer client failed: " + Files.readString(log));
        }
    }

    private static void configure(ProcessBuilder builder, int port) {
        Map<String, String> environment = builder.environment();
        environment.put("KYU_RMI_HOST", "127.0.0.1");
        environment.put("KYU_RMI_PORT", Integer.toString(port));
        environment.put("KYU_REQUEST_WORKERS", "4");
        environment.put("KYU_NOTIFICATION_WORKERS", "4");
    }

    private static Process startDelayedServer(int port, Path log) throws IOException {
        List<String> command = List.of(
                JAVA, "-cp", CLASSPATH, "kyu.campusgrade.app.ServerMain");
        ProcessBuilder builder = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(log.toFile());
        configure(builder, port);
        builder.environment().put("KYU_TEST_REQUEST_DELAY_MS", "5000");
        return builder.start();
    }

    private static void waitForText(Path file, String text, Process process, Duration timeout) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (Files.exists(file) && Files.readString(file).contains(text)) {
                return;
            }
            if (!process.isAlive()) {
                throw new AssertionError("Process exited before " + text + ": " + Files.readString(file));
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Timed out waiting for " + text + " in " + file);
    }

    private static int availablePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static void stop(Process process) throws InterruptedException {
        if (process != null && process.isAlive()) {
            process.destroy();
            if (!process.waitFor(3, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor(3, TimeUnit.SECONDS);
            }
        }
    }
}
