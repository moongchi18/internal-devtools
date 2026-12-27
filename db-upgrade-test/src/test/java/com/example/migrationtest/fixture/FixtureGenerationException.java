package com.example.migrationtest.fixture;

public class FixtureGenerationException extends RuntimeException {
    public FixtureGenerationException(String message) {
        super(message);
    }

    public FixtureGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
