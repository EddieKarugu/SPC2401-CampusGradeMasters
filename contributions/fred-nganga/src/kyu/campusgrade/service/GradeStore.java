package kyu.campusgrade.service;

import kyu.campusgrade.api.GradeFaultException;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class GradeStore {
    private record MarkKey(String studentId, String unitCode) {}
    private record Receipt(String studentId, String unitCode, int mark) {}
    public record SubmissionResult(boolean applied) {}

    private final Map<MarkKey, Integer> marks = new HashMap<>();
    private final Map<String, Receipt> receipts = new HashMap<>();
    private final Set<String> knownStudents = new HashSet<>();
    private long submittedCount;

    public synchronized SubmissionResult submit(
            String studentId, String unitCode, int mark, String requestId)
            throws GradeFaultException {
        requireText(studentId, "studentId");
        requireText(unitCode, "unitCode");
        requireText(requestId, "requestId");

        Receipt previous = receipts.get(requestId);
        if (previous != null) {
            if (!previous.equals(new Receipt(studentId, unitCode, mark))) {
                throw new GradeFaultException(
                        "IDEMPOTENCY_CONFLICT", "Request ID was already used for a different submission");
            }
            return new SubmissionResult(false);
        }

        if (mark < 0 || mark > 100) {
            throw new GradeFaultException("INVALID_MARK", "Mark must be between 0 and 100");
        }

        marks.put(new MarkKey(studentId, unitCode), mark);
        knownStudents.add(studentId);
        receipts.put(requestId, new Receipt(studentId, unitCode, mark));
        submittedCount++;
        return new SubmissionResult(true);
    }

    public synchronized int getMark(String studentId, String unitCode)
            throws GradeFaultException {
        requireText(studentId, "studentId");
        requireText(unitCode, "unitCode");
        if (!knownStudents.contains(studentId)) {
            throw new GradeFaultException("UNKNOWN_STUDENT", "No student is registered with ID " + studentId);
        }
        Integer mark = marks.get(new MarkKey(studentId, unitCode));
        if (mark == null) {
            throw new GradeFaultException("MARK_NOT_FOUND", "No mark is recorded for " + unitCode);
        }
        return mark;
    }

    public synchronized void registerStudent(String studentId) throws GradeFaultException {
        requireText(studentId, "studentId");
        knownStudents.add(studentId);
    }

    public synchronized long submittedCount() {
        return submittedCount;
    }

    private static void requireText(String value, String field) throws GradeFaultException {
        if (value == null || value.isBlank()) {
            throw new GradeFaultException("INVALID_INPUT", field + " must not be blank");
        }
    }
}
