package kyu.campusgrade.lecturer;

import kyu.campusgrade.api.GradeFaultException;

import java.rmi.RemoteException;
import java.time.Instant;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class RemoteCalls {
    static {
        String timeout = System.getenv().getOrDefault("KYU_CALL_TIMEOUT_MS", "3000");
        System.setProperty("sun.rmi.transport.connectionTimeout", timeout);
        System.setProperty("sun.rmi.transport.tcp.responseTimeout", timeout);
    }

    private RemoteCalls() {}

    public static <T> T invoke(String operation, Callable<T> call)
            throws RemoteException, GradeFaultException {
        int attempts = positiveEnv("KYU_MAX_ATTEMPTS", 3);
        long timeoutMillis = positiveEnv("KYU_CALL_TIMEOUT_MS", 3000);
        RemoteException lastFailure = null;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            FutureTask<T> task = new FutureTask<>(call);
            Thread worker = new Thread(task, "rmi-" + operation + "-" + attempt);
            worker.setDaemon(true);
            worker.start();
            try {
                return task.get(timeoutMillis, TimeUnit.MILLISECONDS);
            } catch (TimeoutException exception) {
                task.cancel(true);
                lastFailure = new RemoteException("Timed out during " + operation, exception);
                logFailure(operation, attempt, lastFailure);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new RemoteException("Interrupted during " + operation, exception);
            } catch (ExecutionException exception) {
                Throwable cause = exception.getCause();
                if (cause instanceof GradeFaultException gradeFault) {
                    throw gradeFault;
                }
                if (cause instanceof RemoteException remoteException) {
                    lastFailure = remoteException;
                    logFailure(operation, attempt, remoteException);
                } else {
                    throw new RemoteException("Unexpected failure during " + operation, cause);
                }
            }
            if (attempt < attempts) {
                try {
                    Thread.sleep(Math.min(100L * attempt, 500L));
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new RemoteException("Interrupted before retrying " + operation, exception);
                }
            }
        }
        throw new RemoteException(operation + " failed after " + attempts + " attempts", lastFailure);
    }

    private static void logFailure(String operation, int attempt, RemoteException exception) {
        System.err.printf("%s REMOTE_CALL_FAILURE operation=%s attempt=%d detail=%s%n",
                Instant.now(), operation, attempt, exception.getMessage());
    }

    private static int positiveEnv(String name, int fallback) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 1) {
                throw new NumberFormatException("must be positive");
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalStateException(name + " must be a positive integer", exception);
        }
    }
}
