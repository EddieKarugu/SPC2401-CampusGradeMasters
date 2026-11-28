package kyu.campusgrade.api;

import java.io.Serial;

public final class GradeFaultException extends Exception {
    @Serial
    private static final long serialVersionUID = 1L;

    private final String code;

    public GradeFaultException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
