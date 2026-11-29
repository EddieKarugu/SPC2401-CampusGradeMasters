package kyu.campusgrade.lecturer;

import kyu.campusgrade.api.GradeFaultException;
import kyu.campusgrade.api.GradeService;
import kyu.campusgrade.app.Config;

import java.rmi.registry.LocateRegistry;
import java.util.UUID;

public final class LecturerClient {
    private LecturerClient() {}

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            usage();
            return;
        }
        GradeService service = (GradeService) LocateRegistry
                .getRegistry(Config.requiredHost(), Config.requiredPort())
                .lookup(Config.SERVICE_NAME);
        try {
            switch (args[0]) {
                case "submit" -> submit(service, args);
                case "get" -> get(service, args);
                case "publish" -> publish(service, args);
                default -> usage();
            }
        } catch (GradeFaultException exception) {
            FailureLog.append("VALIDATION_FAILURE code=" + exception.getCode() + " detail=" + exception.getMessage());
            System.err.printf("GRADE_ERROR code=%s message=%s%n", exception.getCode(), exception.getMessage());
            System.exit(2);
        }
    }

    private static void submit(GradeService service, String[] args) throws Exception {
        if (args.length < 4 || args.length > 5) {
            usage();
            return;
        }
        String student = args[1];
        String unit = args[2];
        int mark = Integer.parseInt(args[3]);
        String requestId = args.length == 5 ? args[4] : UUID.randomUUID().toString();
        RemoteCalls.invoke("submitMark", () -> {
            service.submitMark(student, unit, mark, requestId);
            return null;
        });
        System.out.printf("SUBMITTED requestId=%s%n", requestId);
    }

    private static void get(GradeService service, String[] args) throws Exception {
        if (args.length != 3) {
            usage();
            return;
        }
        int mark = RemoteCalls.invoke("getMark", () -> service.getMark(args[1], args[2]));
        System.out.printf("MARK student=%s unit=%s value=%d%n", args[1], args[2], mark);
    }

    private static void publish(GradeService service, String[] args) throws Exception {
        if (args.length < 2 || args.length > 3) {
            usage();
            return;
        }
        String requestId = args.length == 3 ? args[2] : UUID.randomUUID().toString();
        RemoteCalls.invoke("publishMarks", () -> {
            service.publishMarks(args[1], requestId);
            return null;
        });
        System.out.printf("PUBLISH_REQUESTED unit=%s requestId=%s%n", args[1], requestId);
    }

    private static void usage() {
        System.out.println("Usage: LecturerClient submit <studentId> <unitCode> <mark> [requestId]");
        System.out.println("       LecturerClient get <studentId> <unitCode>");
        System.out.println("       LecturerClient publish <unitCode> [requestId]");
    }
}
