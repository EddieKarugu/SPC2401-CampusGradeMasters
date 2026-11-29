package kyu.campusgrade.student;

import kyu.campusgrade.api.GradeFaultException;
import kyu.campusgrade.api.GradeService;
import kyu.campusgrade.app.Config;
import kyu.campusgrade.lecturer.RemoteCalls;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.server.UnicastRemoteObject;
import java.time.Instant;

public final class StudentClient {
    private StudentClient() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 4) {
            System.out.println("Usage: StudentClient <studentId> <unitCode> <leaseMillis> <waitMillis>");
            return;
        }
        String studentId = args[0];
        String unitCode = args[1];
        long leaseMillis = Long.parseLong(args[2]);
        long waitMillis = Long.parseLong(args[3]);
        GradeService service = (GradeService) LocateRegistry
                .getRegistry(Config.requiredHost(), Config.requiredPort())
                .lookup(Config.SERVICE_NAME);
        StudentListenerImpl listener = new StudentListenerImpl();
        try {
            RemoteCalls.invoke("subscribe", () -> {
                service.subscribe(studentId, unitCode, listener, leaseMillis);
                return null;
            });
            System.out.printf("%s STUDENT_SUBSCRIBED student=%s unit=%s leaseMs=%d%n",
                    Instant.now(), studentId, unitCode, leaseMillis);
            if (!listener.awaitNotification(waitMillis)) {
                System.out.printf("%s NOTIFICATION_TIMEOUT student=%s%n", Instant.now(), studentId);
            }
        } catch (GradeFaultException | RemoteException exception) {
            System.err.printf("%s STUDENT_REMOTE_ERROR student=%s reason=%s%n",
                    Instant.now(), studentId, exception.getMessage());
            throw exception;
        } finally {
            try {
                RemoteCalls.invoke("unsubscribe", () -> {
                    service.unsubscribe(studentId);
                    return null;
                });
            } catch (GradeFaultException | RemoteException exception) {
                System.err.printf("%s UNSUBSCRIBE_FAILED student=%s reason=%s%n",
                        Instant.now(), studentId, exception.getMessage());
            }
            UnicastRemoteObject.unexportObject(listener, true);
        }
    }
}
