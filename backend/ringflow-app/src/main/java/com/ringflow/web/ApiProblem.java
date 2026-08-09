package com.ringflow.web;

import java.net.URI;
import java.util.List;
import java.util.UUID;

public record ApiProblem(
        URI type,
        String title,
        int status,
        String detail,
        String code,
        String messageKey,
        List<FieldError> fieldErrors,
        RecoveryAction recoveryAction,
        UUID correlationId) {

    public record FieldError(String path, String code, String messageKey) {}

    public enum RecoveryAction {
        SIGN_IN,
        REQUEST_ACCESS,
        RELOAD,
        REVIEW_DIFF,
        RETRY_LATER,
        REPLACE_FILE,
        CONTACT_ADMIN,
        NONE,
        UNKNOWN
    }
}
