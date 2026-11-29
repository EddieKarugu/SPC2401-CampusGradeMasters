package kyu.campusgrade;

import kyu.campusgrade.api.GradeService;
import kyu.campusgrade.app.Config;
import kyu.campusgrade.lecturer.RemoteCalls;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.time.Instant;

public final class FailureProbeClient {
    private FailureProbeClient() {}

    public static void main(String[] args) throws Exception {
        GradeService service = (GradeService) LocateRegistry
                .getRegistry(Config.requiredHost(), Config.requiredPort())
                .lookup(Config.SERVICE_NAME);
        System.out.printf("%s FAILURE_PROBE_STARTED%n", Instant.now());
        try {
            RemoteCalls.invoke("failureProbe", () -> service.getMark("KYU001", "SPC2401"));
            throw new AssertionError("Expected the server to stop during the remote call");
        } catch (RemoteException exception) {
            System.out.printf("%s FAILURE_PROBE_REMOTE_EXCEPTION detail=%s%n",
                    Instant.now(), exception.getMessage());
        }
    }
}
