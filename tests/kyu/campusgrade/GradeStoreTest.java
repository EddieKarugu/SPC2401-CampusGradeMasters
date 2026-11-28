package kyu.campusgrade;

import kyu.campusgrade.api.GradeFaultException;
import kyu.campusgrade.service.GradeStore;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class GradeStoreTest {
    private static int assertions;

    private GradeStoreTest() {}

    public static void main(String[] args) throws Exception {
        acceptsValidMarkAndReadsIt();
        rejectsMarksOutsideRange();
        retriesApplyOnlyOnce();
        requestIdCannotBeReusedForDifferentData();
        distinguishesUnknownStudentAndMissingMark();
        concurrentSubmissionsDoNotLoseUpdates();
        System.out.printf("UNIT_TESTS_PASS assertions=%d%n", assertions);
    }

    private static void acceptsValidMarkAndReadsIt() throws Exception {
        GradeStore store = new GradeStore();
        check(store.submit("KYU001", "SPC2401", 78, "req-1").applied(), "first submission should apply");
        equal(78, store.getMark("KYU001", "SPC2401"), "saved mark");
    }

    private static void rejectsMarksOutsideRange() throws Exception {
        GradeStore store = new GradeStore();
        expectCode("INVALID_MARK", () -> store.submit("KYU002", "SPC2401", 150, "bad-high"));
        expectCode("INVALID_MARK", () -> store.submit("KYU002", "SPC2401", -1, "bad-low"));
    }

    private static void retriesApplyOnlyOnce() throws Exception {
        GradeStore store = new GradeStore();
        check(store.submit("KYU003", "SPC2401", 71, "retry-1").applied(), "initial request applies");
        check(!store.submit("KYU003", "SPC2401", 71, "retry-1").applied(), "retry is recognized");
        equal(1L, store.submittedCount(), "retry does not increment count");
    }

    private static void requestIdCannotBeReusedForDifferentData() throws Exception {
        GradeStore store = new GradeStore();
        store.submit("KYU004", "SPC2401", 60, "same-id");
        expectCode("IDEMPOTENCY_CONFLICT",
                () -> store.submit("KYU004", "SPC2401", 61, "same-id"));
    }

    private static void distinguishesUnknownStudentAndMissingMark() throws Exception {
        GradeStore store = new GradeStore();
        expectCode("UNKNOWN_STUDENT", () -> store.getMark("UNKNOWN", "SPC2401"));
        store.registerStudent("KYU005");
        expectCode("MARK_NOT_FOUND", () -> store.getMark("KYU005", "SPC2401"));
    }

    private static void concurrentSubmissionsDoNotLoseUpdates() throws Exception {
        int clients = 40;
        GradeStore store = new GradeStore();
        ExecutorService workers = Executors.newFixedThreadPool(clients);
        CountDownLatch ready = new CountDownLatch(clients);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger failures = new AtomicInteger();
        List<java.util.concurrent.Future<?>> calls = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            int index = i;
            calls.add(workers.submit(() -> {
                ready.countDown();
                start.await();
                store.submit("KYU" + index, "SPC2401", index % 101, "concurrent-" + index);
                return null;
            }));
        }
        check(ready.await(5, TimeUnit.SECONDS), "all concurrent clients are ready");
        start.countDown();
        for (var call : calls) {
            try {
                call.get(10, TimeUnit.SECONDS);
            } catch (Exception exception) {
                failures.incrementAndGet();
            }
        }
        workers.shutdownNow();
        equal(0, failures.get(), "concurrent call failures");
        equal((long) clients, store.submittedCount(), "all concurrent writes were counted");
    }

    private static void expectCode(String code, CheckedAction action) throws Exception {
        try {
            action.run();
            throw new AssertionError("Expected GradeFaultException with code " + code);
        } catch (GradeFaultException exception) {
            equal(code, exception.getCode(), "fault code");
        }
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void equal(Object expected, Object actual, String message) {
        assertions++;
        if (!expected.equals(actual)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }
}
