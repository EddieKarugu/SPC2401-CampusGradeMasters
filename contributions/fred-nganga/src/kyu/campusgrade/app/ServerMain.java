package kyu.campusgrade.app;

import kyu.campusgrade.service.GradeServiceImpl;

import java.rmi.registry.LocateRegistry;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;

public final class ServerMain {
    private ServerMain() {}

    public static void main(String[] args) throws Exception {
        String host = Config.requiredHost();
        int port = Config.requiredPort();
        int workers = Config.positiveInt("KYU_REQUEST_WORKERS", 8);
        int notificationWorkers = Config.positiveInt("KYU_NOTIFICATION_WORKERS", 20);
        int testRequestDelayMillis = Config.positiveInt("KYU_TEST_REQUEST_DELAY_MS", 0);
        System.setProperty("java.rmi.server.hostname", host);

        GradeServiceImpl service = new GradeServiceImpl(workers, notificationWorkers, testRequestDelayMillis);
        Runtime.getRuntime().addShutdownHook(new Thread(service::close, "grade-service-shutdown"));
        LocateRegistry.getRegistry(host, port).rebind(Config.SERVICE_NAME, service);
        System.out.printf("%s SERVICE_BOUND name=%s host=%s registryPort=%d workers=%d notifications=%d%n",
                Instant.now(), Config.SERVICE_NAME, host, port, workers, notificationWorkers);
        new CountDownLatch(1).await();
    }
}
