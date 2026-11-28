package kyu.campusgrade.app;

public final class Config {
    public static final String SERVICE_NAME = "GradeService";

    private Config() {}

    public static String requiredHost() {
        String host = System.getenv("KYU_RMI_HOST");
        if (host == null || host.isBlank()) {
            throw new IllegalStateException("Set KYU_RMI_HOST to the registry/server host name");
        }
        return host;
    }

    public static int requiredPort() {
        String value = System.getenv("KYU_RMI_PORT");
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Set KYU_RMI_PORT to the registry port");
        }
        try {
            int port = Integer.parseInt(value);
            if (port < 1 || port > 65535) {
                throw new NumberFormatException("outside valid port range");
            }
            return port;
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("KYU_RMI_PORT must be an integer from 1 to 65535", exception);
        }
    }

    public static int positiveInt(String variable, int fallback) {
        String value = System.getenv(variable);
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
            throw new IllegalStateException(variable + " must be a positive integer", exception);
        }
    }
}
