package com.cloudmetrics.service.impl;

public class MetricsCollectionException extends RuntimeException {
    public MetricsCollectionException(String message) {
        super(message);
    }

    public MetricsCollectionException(String message, Throwable cause) {
        super(message, cause);
    }
}