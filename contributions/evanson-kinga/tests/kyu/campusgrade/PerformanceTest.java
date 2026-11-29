package kyu.campusgrade;

import kyu.campusgrade.api.GradeFaultException;
import kyu.campusgrade.api.GradeService;
import kyu.campusgrade.app.Config;
import kyu.campusgrade.service.GradeServiceImpl;
import kyu.campusgrade.service.GradeStore;

import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

public final class PerformanceTest {
    private static final int ITERATIONS_PER_WORKER = 1_000;

    private PerformanceTest() {}

    public static void main(String[] args) throws Exception {
        Path output = Path.of(args.length == 0 ? "evidence/performance.csv" : args[0]);
        Path parent = output.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        System.setProperty("java.rmi.server.hostname", "127.0.0.1");
        Registry registry = LocateRegistry.createRegistry(availablePort());
        GradeServiceImpl implementation = new GradeServiceImpl(16, 4);
        GradeStore localStore = new GradeStore();
        String requestId = "performance-seed";
        implementation.submitMark("KYU-PERF", "SPC2401", 85, requestId);
        localStore.submit("KYU-PERF", "SPC2401", 85, requestId);
        registry.rebind(Config.SERVICE_NAME, implementation);
        GradeService remote = (GradeService) registry.lookup(Config.SERVICE_NAME);

        try (BufferedWriter writer = Files.newBufferedWriter(output)) {
            writer.write("mode,workers,calls,mean_latency_ms,throughput_per_sec");
            writer.newLine();
            for (int workers : new int[]{1, 2, 4, 8, 16}) {
                Result local = measure(workers, () -> localStore.getMark("KYU-PERF", "SPC2401"));
                Result rmi = measure(workers, () -> remote.getMark("KYU-PERF", "SPC2401"));
                write(writer, "local", workers, local);
                write(writer, "rmi-loopback", workers, rmi);
            }
        } finally {
            implementation.close();
            java.rmi.server.UnicastRemoteObject.unexportObject(registry, true);
        }
        System.out.printf("PERFORMANCE_RESULTS_WRITTEN path=%s runtime=%s%n",
                output, Runtime.version());
    }

    private static Result measure(int workers, GradeLookup lookup) throws Exception {
        int calls = workers * ITERATIONS_PER_WORKER;
        ExecutorService pool = Executors.newFixedThreadPool(workers);
        CountDownLatch ready = new CountDownLatch(workers);
        CountDownLatch start = new CountDownLatch(1);
        LongAdder totalLatency = new LongAdder();
        for (int worker = 0; worker < workers; worker++) {
            pool.submit(() -> {
                ready.countDown();
                start.await();
                for (int i = 0; i < ITERATIONS_PER_WORKER; i++) {
                    long before = System.nanoTime();
                    lookup.get();
                    totalLatency.add(System.nanoTime() - before);
                }
                return null;
            });
        }
        if (!ready.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Benchmark workers did not become ready");
        }
        long startTime = System.nanoTime();
        start.countDown();
        pool.shutdown();
        if (!pool.awaitTermination(2, TimeUnit.MINUTES)) {
            pool.shutdownNow();
            throw new IllegalStateException("Benchmark did not finish");
        }
        long elapsed = System.nanoTime() - startTime;
        double meanMillis = totalLatency.doubleValue() / calls / 1_000_000.0;
        double throughput = calls / (elapsed / 1_000_000_000.0);
        return new Result(calls, meanMillis, throughput);
    }

    private static void write(BufferedWriter writer, String mode, int workers, Result result)
            throws Exception {
        writer.write(String.format(java.util.Locale.ROOT, "%s,%d,%d,%.6f,%.2f",
                mode, workers, result.calls(), result.meanLatencyMillis(), result.throughputPerSecond()));
        writer.newLine();
        writer.flush();
        System.out.printf("BENCHMARK mode=%s workers=%d calls=%d meanMs=%.6f throughput=%.2f/s%n",
                mode, workers, result.calls(), result.meanLatencyMillis(), result.throughputPerSecond());
    }

    private static int availablePort() throws java.io.IOException {
        try (java.net.ServerSocket socket = new java.net.ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private record Result(int calls, double meanLatencyMillis, double throughputPerSecond) {}

    @FunctionalInterface
    private interface GradeLookup {
        int get() throws GradeFaultException, java.rmi.RemoteException;
    }
}
