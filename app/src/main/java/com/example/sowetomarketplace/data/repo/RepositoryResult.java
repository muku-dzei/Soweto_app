package com.example.sowetomarketplace.data.repo;

public final class RepositoryResult<T> {
    public enum Code { DUPLICATE_EMAIL, INVALID_CREDENTIALS, ROLE_MISMATCH, VALIDATION, INSUFFICIENT_STOCK, UNAVAILABLE_ITEM, LISTING_CONFLICT, DATABASE_FAILURE }
    public final T value;
    public final Code code;
    public final String message;

    private RepositoryResult(T value, Code code, String message) {
        this.value = value; this.code = code; this.message = message;
    }
    public static <T> RepositoryResult<T> success(T value) { return new RepositoryResult<>(value, null, null); }
    public static <T> RepositoryResult<T> failure(Code code, String message) { return new RepositoryResult<>(null, code, message); }
    public boolean isSuccess() { return code == null; }
}
