package kyu.campusgrade.service;

import kyu.campusgrade.api.GradeFaultException;
import kyu.campusgrade.api.GradeService;
import kyu.campusgrade.api.StudentListener;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

public final class GradeServiceImpl extends UnicastRemoteObject implements GradeService, AutoCloseable {
    private record Subscription(String unitCode, StudentListener listener, long expiresAtMillis) {}

    private static final long MAX_LEASE_MILLIS = TimeUnit.DAYS.toMillis(30);
    private final GradeStore store;
    private final ExecutorService requestWorkers;
    private final ExecutorService notificationWorkers;
    private final Map<String, Subscription> subscriptions = new ConcurrentHashMap<>();
    private final Map<String, String> publishReceipts = new ConcurrentHashMap<>();
    private final java.util.concurrent.ScheduledExecutorService leaseReaper;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final long requestDelayMillis;

    public GradeServiceImpl(int workerCount, int notificationThreadCount) throws RemoteException {
        this(workerCount, notificationThreadCount, 0);
    }

    public GradeServiceImpl(int workerCount, int notificationThreadCount, long requestDelayMillis)
            throws RemoteException {
        super(0);
        if (workerCount < 1 || notificationThreadCount < 1 || requestDelayMillis < 0) {
            throw new IllegalArgumentException("Thread counts must be positive and delay must not be negative");
        }
        this.requestDelayMillis = requestDelayMillis;
        this.store = new GradeStore();
        this.requestWorkers = Executors.newFixedThreadPool(workerCount);
        this.notificationWorkers = Executors.newFixedThreadPool(notificationThreadCount);
        this.leaseReaper = Executors.newSingleThreadScheduledExecutor();
        this.leaseReaper.scheduleAtFixedRate(this::removeExpiredSubscriptions, 1, 1, TimeUnit.MINUTES);
    }

    @Override
    public void submitMark(String studentId, String unitCode, int mark, String requestId)
            throws RemoteException, GradeFaultException {
        execute(() -> {
            GradeStore.SubmissionResult result = store.submit(studentId, unitCode, mark, requestId);
            if (result.applied()) {
                System.out.printf("%s SUBMITTED student=%s unit=%s mark=%d request=%s%n",
                        Instant.now(), studentId, unitCode, mark, requestId);
            } else {
                System.out.printf("%s DUPLICATE_SUBMISSION request=%s%n", Instant.now(), requestId);
            }
            return null;
        });
    }

    @Override
    public int getMark(String studentId, String unitCode) throws RemoteException, GradeFaultException {
        return execute(() -> store.getMark(studentId, unitCode));
    }

    @Override
    public void publishMarks(String unitCode) throws RemoteException, GradeFaultException {
        publishMarks(unitCode, UUID.randomUUID().toString());
    }

    @Override
    public void publishMarks(String unitCode, String requestId) throws RemoteException, GradeFaultException {
        execute(() -> {
            if (unitCode == null || unitCode.isBlank()) {
                throw new GradeFaultException("INVALID_INPUT", "unitCode must not be blank");
            }
            if (requestId == null || requestId.isBlank()) {
                throw new GradeFaultException("INVALID_INPUT", "requestId must not be blank");
            }
            String previousUnit = publishReceipts.putIfAbsent(requestId, unitCode);
            if (previousUnit != null) {
                if (!previousUnit.equals(unitCode)) {
                    throw new GradeFaultException(
                            "IDEMPOTENCY_CONFLICT", "Publish request ID was already used for a different unit");
                }
                System.out.printf("%s DUPLICATE_PUBLISH request=%s unit=%s%n",
                        Instant.now(), requestId, unitCode);
                return null;
            }
            long now = System.currentTimeMillis();
            List<Map.Entry<String, Subscription>> targets = new ArrayList<>();
            subscriptions.forEach((studentId, subscription) -> {
                if (subscription.expiresAtMillis() > now
                        && (subscription.unitCode() == null || subscription.unitCode().equals(unitCode))) {
                    targets.add(Map.entry(studentId, subscription));
                }
            });
            for (Map.Entry<String, Subscription> target : targets) {
                notificationWorkers.execute(() -> notifyStudent(target.getKey(), target.getValue(), unitCode));
            }
            System.out.printf("%s PUBLISH_QUEUED unit=%s subscribers=%d%n",
                    Instant.now(), unitCode, targets.size());
            return null;
        });
    }

    @Override
    public void subscribe(String studentId, StudentListener listener)
            throws RemoteException, GradeFaultException {
        subscribe(studentId, null, listener, TimeUnit.DAYS.toMillis(2));
    }

    @Override
    public void subscribe(String studentId, StudentListener listener, long leaseMillis)
            throws RemoteException, GradeFaultException {
        subscribe(studentId, null, listener, leaseMillis);
    }

    @Override
    public void subscribe(String studentId, String unitCode, StudentListener listener, long leaseMillis)
            throws RemoteException, GradeFaultException {
        execute(() -> {
            if (studentId == null || studentId.isBlank()) {
                throw new GradeFaultException("INVALID_INPUT", "studentId must not be blank");
            }
            if (unitCode != null && unitCode.isBlank()) {
                throw new GradeFaultException("INVALID_INPUT", "unitCode must not be blank");
            }
            if (listener == null) {
                throw new GradeFaultException("INVALID_INPUT", "listener must not be null");
            }
            if (leaseMillis <= 0 || leaseMillis > MAX_LEASE_MILLIS) {
                throw new GradeFaultException("INVALID_LEASE", "Lease must be between 1 ms and 30 days");
            }
            store.registerStudent(studentId);
            subscriptions.put(studentId,
                    new Subscription(unitCode, listener, System.currentTimeMillis() + leaseMillis));
            System.out.printf("%s SUBSCRIBED student=%s unit=%s leaseMs=%d%n",
                    Instant.now(), studentId, unitCode == null ? "*" : unitCode, leaseMillis);
            return null;
        });
    }

    @Override
    public void unsubscribe(String studentId) throws RemoteException, GradeFaultException {
        execute(() -> {
            if (studentId == null || studentId.isBlank()) {
                throw new GradeFaultException("INVALID_INPUT", "studentId must not be blank");
            }
            subscriptions.remove(studentId);
            System.out.printf("%s UNSUBSCRIBED student=%s%n", Instant.now(), studentId);
            return null;
        });
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            leaseReaper.shutdownNow();
            requestWorkers.shutdownNow();
            notificationWorkers.shutdownNow();
            try {
                UnicastRemoteObject.unexportObject(this, true);
            } catch (java.rmi.NoSuchObjectException ignored) {
                System.err.printf("%s SERVICE_UNEXPORT_ALREADY_CLOSED%n", Instant.now());
            }
        }
    }

    private <T> T execute(Callable<T> action) throws RemoteException, GradeFaultException {
        if (closed.get()) {
            throw new RemoteException("GradeService is shutting down");
        }
        Future<T> future = requestWorkers.submit(() -> {
            if (requestDelayMillis > 0) {
                Thread.sleep(requestDelayMillis);
            }
            return action.call();
        });
        try {
            return future.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new RemoteException("Interrupted while processing request", exception);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            if (cause instanceof GradeFaultException gradeFault) {
                throw gradeFault;
            }
            if (cause instanceof RemoteException remoteException) {
                throw remoteException;
            }
            throw new RemoteException("Request failed", cause);
        }
    }

    private void notifyStudent(String studentId, Subscription subscription, String unitCode) {
        try {
            subscription.listener().markPublished(unitCode);
            System.out.printf("%s CALLBACK_OK student=%s unit=%s%n", Instant.now(), studentId, unitCode);
        } catch (RemoteException exception) {
            System.err.printf("%s CALLBACK_FAILED student=%s unit=%s reason=%s%n",
                    Instant.now(), studentId, unitCode, exception.getMessage());
            subscriptions.remove(studentId, subscription);
        }
    }

    private void removeExpiredSubscriptions() {
        long now = System.currentTimeMillis();
        subscriptions.forEach((studentId, subscription) -> {
            if (subscription.expiresAtMillis() <= now && subscriptions.remove(studentId, subscription)) {
                System.out.printf("%s LEASE_EXPIRED student=%s%n", Instant.now(), studentId);
            }
        });
    }
}
