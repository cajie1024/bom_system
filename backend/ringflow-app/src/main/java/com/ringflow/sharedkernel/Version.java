package com.ringflow.sharedkernel;

public record Version(long value) {
    public Version {
        if (value < 1) {
            throw new IllegalArgumentException("version must be positive");
        }
    }

    public Version next() {
        return new Version(Math.addExact(value, 1));
    }
}

