package com.campusbite.util;

/**
 * Generic response wrapper returned by service operations.
 *
 * @param <T> payload type
 */
public class ServiceResponse<T> {

    private final boolean success;
    private final T data;
    private final String message;

    public ServiceResponse(boolean success, T data, String message) {
        this.success = success;
        this.data = data;
        this.message = message;
    }

    public static <T> ServiceResponse<T> ok(T data, String message) {
        return new ServiceResponse<>(true, data, message);
    }

    public static <T> ServiceResponse<T> fail(String message) {
        return new ServiceResponse<>(false, null, message);
    }

    public boolean isSuccess() {
        return success;
    }

    public T getData() {
        return data;
    }

    public String getMessage() {
        return message;
    }
}
