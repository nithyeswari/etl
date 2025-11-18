package com.etl.infrastructure.parallel;

import java.util.concurrent.*;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Executor using Java 21 Virtual Threads for lightweight concurrency.
 * Handles thousands of concurrent tasks efficiently without traditional thread pool overhead.
 */
public class VirtualThreadExecutor {

    private final ExecutorService executor;
    private final int parallelism;

    public VirtualThreadExecutor(int parallelism) {
        this.parallelism = parallelism;
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
    }

    public VirtualThreadExecutor() {
        this(Runtime.getRuntime().availableProcessors());
    }

    /**
     * Process items in parallel using virtual threads
     */
    public <T, R> List<R> processParallel(Stream<T> items, Function<T, R> processor) {
        return items
            .parallel()
            .map(processor)
            .toList();
    }

    /**
     * Process items in parallel with controlled concurrency
     */
    public <T, R> List<CompletableFuture<R>> submitTasks(Stream<T> items, Function<T, R> processor) {
        return items
            .map(item -> CompletableFuture.supplyAsync(() -> processor.apply(item), executor))
            .toList();
    }

    /**
     * Process items in parallel and wait for all to complete
     */
    public <T, R> List<R> processAndWait(Stream<T> items, Function<T, R> processor) throws InterruptedException, ExecutionException {
        List<CompletableFuture<R>> futures = submitTasks(items, processor);

        // Wait for all to complete
        CompletableFuture<Void> allOf = CompletableFuture.allOf(
            futures.toArray(new CompletableFuture[0])
        );

        allOf.join();

        // Collect results
        return futures.stream()
            .map(CompletableFuture::join)
            .toList();
    }

    /**
     * Process items with batching for better throughput
     */
    public <T, R> List<R> processBatched(Stream<T> items, int batchSize, Function<List<T>, List<R>> batchProcessor) {
        var batches = partition(items.toList(), batchSize);

        return batches.parallelStream()
            .flatMap(batch -> batchProcessor.apply(batch).stream())
            .toList();
    }

    /**
     * Process with result or error handling
     */
    public <T, R> List<ProcessResult<R>> processWithErrorHandling(Stream<T> items, Function<T, R> processor) {
        return items
            .parallel()
            .map(item -> {
                try {
                    R result = processor.apply(item);
                    return new ProcessResult<>(result, null);
                } catch (Exception e) {
                    return new ProcessResult<R>(null, e);
                }
            })
            .toList();
    }

    /**
     * Partition a list into batches
     */
    private <T> List<List<T>> partition(List<T> list, int batchSize) {
        int size = list.size();
        int numBatches = (size + batchSize - 1) / batchSize;

        return Stream.iterate(0, i -> i < numBatches, i -> i + 1)
            .map(i -> {
                int start = i * batchSize;
                int end = Math.min(start + batchSize, size);
                return list.subList(start, end);
            })
            .toList();
    }

    /**
     * Shutdown the executor
     */
    public void shutdown() {
        executor.shutdown();
    }

    /**
     * Shutdown and wait for termination
     */
    public void shutdownAndWait(long timeout, TimeUnit unit) throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(timeout, unit)) {
            executor.shutdownNow();
        }
    }

    /**
     * Result wrapper for error handling
     */
    public record ProcessResult<R>(R result, Exception error) {
        public boolean isSuccess() {
            return error == null;
        }

        public boolean isFailure() {
            return error != null;
        }

        public R getOrThrow() throws Exception {
            if (error != null) {
                throw error;
            }
            return result;
        }
    }
}
