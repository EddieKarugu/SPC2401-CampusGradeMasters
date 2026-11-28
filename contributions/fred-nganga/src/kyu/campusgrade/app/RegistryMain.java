package kyu.campusgrade.app;

import java.rmi.registry.LocateRegistry;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;

public final class RegistryMain {
    private RegistryMain() {}

    public static void main(String[] args) throws Exception {
        int port = Config.requiredPort();
        LocateRegistry.createRegistry(port);
        System.out.printf("%s REGISTRY_READY port=%d%n", Instant.now(), port);
        new CountDownLatch(1).await();
    }
}
