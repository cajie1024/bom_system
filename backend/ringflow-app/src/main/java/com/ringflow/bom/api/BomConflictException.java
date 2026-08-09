package com.ringflow.bom.api;

public final class BomConflictException extends RuntimeException {

    private final String code;

    public BomConflictException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
