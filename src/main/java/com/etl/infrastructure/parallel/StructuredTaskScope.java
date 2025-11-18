package com.etl.infrastructure.parallel;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.Supplier;

/**
 * Structured concurrency for managing related tasks as a unit.
 * Inspired by Java's StructuredTaskScope (preview feature in Java 21).
 *
 * Ensures all subtasks complete before the scope completes,
 * providing automatic cleanup and error propagation.
 */
public class StructuredTaskScope<T> implements AutoCloseable {

    private final ExecutorService executor;
    private final List<Future<T>> futures;
    private final List<Exception> errors;
    private volatile boolean closed;

    public StructuredTaskScope() {
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
        this.futures = new CopyOnWriteArrayList<>();
        this.errors = new CopyOnWriteArrayList<>();
        this.closed = false;
    }

    /**
     * Fork a new subtask
     */
    public Future<T> fork(Supplier<T> task) {
        if (closed) {
            throw new IllegalStateException("Scope is closed");
        }

        Future<T> future = executor.submit(() -> {
            try {
                return task.get();
            } catch (Exception e) {
                errors.add(e);
                throw e;
            }
        });

        futures.add(future);
        return future;
    }

    /**
     * Wait for all subtasks to complete
     */
    public void join() throws InterruptedException {
        for (Future<T> future : futures) {
            try {
                future.get();
            } catch (ExecutionException e) {
                // Error already captured in errors list
            }
        }
    }

    /**
     * Wait with timeout
     */
    public boolean join(long timeout, TimeUnit unit) throws InterruptedException {
        long deadline = System.nanoTime() + unit.toNanos(timeout);

        for (Future<T> future : futures) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                return false;
            }

            try {
                future.get(remaining, TimeUnit.NANOSECONDS);
            } catch (ExecutionException e) {
                // Error already captured
            } catch (TimeoutException e) {
                return false;
            }
        }

        return true;
    }

    /**
     * Get all results
     */
    public List<T> results() throws InterruptedException, ExecutionException {
        List<T> results = new ArrayList<>();

        for (Future<T> future : futures) {
            results.add(future.get());
        }

        return results;
    }

    /**
     * Get all errors
     */
    public List<Exception> errors() {
        return List.copyOf(errors);
    }

    /**
     * Check if any task failed
     */
    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    /**
     * Cancel all running tasks
     */
    public void cancelAll() {
        for (Future<T> future : futures) {
            future.cancel(true);
        }
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            cancelAll();
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Factory method for creating scopes
     */
    public static <T> StructuredTaskScope<T> open() {
        return new StructuredTaskScope<>();
    }
}
