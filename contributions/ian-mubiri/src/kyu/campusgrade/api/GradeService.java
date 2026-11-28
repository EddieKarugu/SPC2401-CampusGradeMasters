package kyu.campusgrade.api;

import java.rmi.Remote;
import java.rmi.RemoteException;

public interface GradeService extends Remote {
    void submitMark(String studentId, String unitCode, int mark, String requestId)
            throws RemoteException, GradeFaultException;

    int getMark(String studentId, String unitCode)
            throws RemoteException, GradeFaultException;

    void publishMarks(String unitCode) throws RemoteException, GradeFaultException;

    void publishMarks(String unitCode, String requestId) throws RemoteException, GradeFaultException;

    void subscribe(String studentId, StudentListener listener)
            throws RemoteException, GradeFaultException;

    void subscribe(String studentId, StudentListener listener, long leaseMillis)
            throws RemoteException, GradeFaultException;

    void subscribe(String studentId, String unitCode, StudentListener listener, long leaseMillis)
            throws RemoteException, GradeFaultException;

    void unsubscribe(String studentId) throws RemoteException, GradeFaultException;
}
