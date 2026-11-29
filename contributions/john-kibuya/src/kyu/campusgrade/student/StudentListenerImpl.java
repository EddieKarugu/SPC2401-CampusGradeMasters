package kyu.campusgrade.student;

import kyu.campusgrade.api.StudentListener;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;

public final class StudentListenerImpl extends UnicastRemoteObject implements StudentListener {
    private final CountDownLatch notification = new CountDownLatch(1);

    public StudentListenerImpl() throws RemoteException {
        super(0);
    }

    @Override
    public void markPublished(String unitCode) {
        System.out.printf("%s MARK_PUBLISHED unit=%s%n", Instant.now(), unitCode);
        notification.countDown();
    }

    public boolean awaitNotification(long timeoutMillis) throws InterruptedException {
        return notification.await(timeoutMillis, java.util.concurrent.TimeUnit.MILLISECONDS);
    }
}
