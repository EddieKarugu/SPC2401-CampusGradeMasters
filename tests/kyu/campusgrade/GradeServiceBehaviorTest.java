package kyu.campusgrade;

import kyu.campusgrade.api.GradeFaultException;
import kyu.campusgrade.service.GradeServiceImpl;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class GradeServiceBehaviorTest {
    private static int assertions;

    private GradeServiceBehaviorTest() {}

    public static void main(String[] args) throws Exception {
        try {
            scopedSubscriptionsReceiveOnlyTheirUnit();
            retriedPublishIsDeliveredOnce();
            unsubscribeStopsFutureNotifications();
            invalidLeaseIsRejected();
            expiredLeaseIsNotNotified();
        } finally {
            service.close();
        }
        System.out.printf("SERVICE_BEHAVIOR_TESTS_PASS assertions=%d%n", assertions);
    }

    private static void scopedSubscriptionsReceiveOnlyTheirUnit() throws Exception {
        RecordingListener listener = new RecordingListener();
        try {
            service.subscribe("scope-student", "SPC2401", listener, TimeUnit.MINUTES.toMillis(1));
            service.publishMarks("SPC1001", "other-unit-event");
            Thread.sleep(100);
            equal(0, listener.calls(), "different unit does not notify subscriber");
            service.publishMarks("SPC2401", "matching-unit-event");
            check(listener.await(1), "matching unit callback arrives");
            equal("SPC2401", listener.lastUnit(), "callback carries unit code");
        } finally {
            UnicastRemoteObject.unexportObject(listener, true);
        }
    }

    private static void retriedPublishIsDeliveredOnce() throws Exception {
        RecordingListener listener = new RecordingListener();
        try {
            service.subscribe("retry-student", "SPC2401", listener, TimeUnit.MINUTES.toMillis(1));
            service.publishMarks("SPC2401", "publish-retry-id");
            check(listener.await(1), "first publish callback arrives");
            service.publishMarks("SPC2401", "publish-retry-id");
            Thread.sleep(100);
            equal(1, listener.calls(), "retried publication does not send duplicate callback");
        } finally {
            service.unsubscribe("retry-student");
            UnicastRemoteObject.unexportObject(listener, true);
        }
    }

    private static void unsubscribeStopsFutureNotifications() throws Exception {
        RecordingListener listener = new RecordingListener();
        try {
            service.subscribe("unsubscribed-student", "SPC2401", listener, TimeUnit.MINUTES.toMillis(1));
            service.unsubscribe("unsubscribed-student");
            service.publishMarks("SPC2401", "after-unsubscribe");
            Thread.sleep(100);
            equal(0, listener.calls(), "unsubscribed listener is not called");
        } finally {
            UnicastRemoteObject.unexportObject(listener, true);
        }
    }

    private static void invalidLeaseIsRejected() throws Exception {
        RecordingListener listener = new RecordingListener();
        try {
            expectCode("INVALID_LEASE",
                    () -> service.subscribe("bad-lease", "SPC2401", listener, 0));
        } finally {
            UnicastRemoteObject.unexportObject(listener, true);
        }
    }

    private static void expiredLeaseIsNotNotified() throws Exception {
        RecordingListener listener = new RecordingListener();
        try {
            service.subscribe("expired-student", "SPC2401", listener, 50);
            Thread.sleep(75);
            service.publishMarks("SPC2401", "after-expiry");
            Thread.sleep(100);
            equal(0, listener.calls(), "expired lease receives no callback");
        } finally {
            service.unsubscribe("expired-student");
            UnicastRemoteObject.unexportObject(listener, true);
        }
    }

    private static GradeServiceImpl service;

    static {
        try {
            service = new GradeServiceImpl(4, 4);
        } catch (RemoteException exception) {
            throw new ExceptionInInitializerError(exception);
        }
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

    private static final class RecordingListener extends UnicastRemoteObject
            implements kyu.campusgrade.api.StudentListener {
        private final AtomicInteger callbackCount = new AtomicInteger();
        private volatile String lastUnit;
        private final java.util.concurrent.CountDownLatch firstCallback =
                new java.util.concurrent.CountDownLatch(1);

        private RecordingListener() throws RemoteException {
            super(0);
        }

        @Override
        public void markPublished(String unitCode) {
            lastUnit = unitCode;
            callbackCount.incrementAndGet();
            firstCallback.countDown();
        }

        private boolean await(long seconds) throws InterruptedException {
            return firstCallback.await(seconds, TimeUnit.SECONDS);
        }

        private int calls() {
            return callbackCount.get();
        }

        private String lastUnit() {
            return lastUnit;
        }
    }
}
