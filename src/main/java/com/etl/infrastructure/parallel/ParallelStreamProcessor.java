package com.etl.infrastructure.parallel;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * High-performance parallel stream processor using virtual threads.
 * Optimized for I/O-bound operations like database reads and file writes.
 */
public class ParallelStreamProcessor<T, R> {

    private final ExecutorService executor;
    private final int parallelism;
    private final int batchSize;

    public ParallelStreamProcessor(int parallelism, int batchSize) {
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
        this.parallelism = parallelism;
        this.batchSize = batchSize;
    }

    public ParallelStreamProcessor() {
        this(Runtime.getRuntime().availableProcessors(), 1000);
    }

    /**
     * Process stream in parallel with specified function
     */
    public Stream<R> process(Stream<T> source, Function<T, R> processor) {
        return source
            .parallel()
            .map(item -> CompletableFuture.supplyAsync(() -> processor.apply(item), executor))
            .map(CompletableFuture::join);
    }

    /**
     * Process with batching for better throughput
     */
    public Stream<R> processBatched(Stream<T> source, Function<List<T>, List<R>> batchProcessor) {
        return partition(source.toList(), batchSize)
            .parallelStream()
            .flatMap(batch -> CompletableFuture.supplyAsync(() -> batchProcessor.apply(batch), executor).join().stream());
    }

    /**
     * Process with error handling
     */
    public ProcessingResult<R> processWithResult(Stream<T> source, Function<T, R> processor) {
        List<R> results = new java.util.concurrent.CopyOnWriteArrayList<>();
        List<ProcessingError<T>> errors = new java.util.concurrent.CopyOnWriteArrayList<>();

        source.parallel().forEach(item -> {
            try {
                R result = processor.apply(item);
                results.add(result);
            } catch (Exception e) {
                errors.add(new ProcessingError<>(item, e));
            }
        });

        return new ProcessingResult<>(results, errors);
    }

    /**
     * Partition stream into batches
     */
    private List<List<T>> partition(List<T> list, int size) {
        int chunks = (list.size() + size - 1) / size;
        return Stream.iterate(0, i -> i < chunks, i -> i + 1)
            .map(i -> {
                int start = i * size;
                int end = Math.min(start + size, list.size());
                return list.subList(start, end);
            })
            .toList();
    }

    /**
     * Shutdown the processor
     */
    public void shutdown() {
        executor.shutdown();
    }

    /**
     * Processing result with successes and failures
     */
    public record ProcessingResult<R>(
        List<R> successes,
        List<ProcessingError<?>> failures
    ) {
        public int totalProcessed() {
            return successes.size() + failures.size();
        }

        public boolean hasErrors() {
            return !failures.isEmpty();
        }

        public double successRate() {
            if (totalProcessed() == 0) return 0.0;
            return (double) successes.size() / totalProcessed() * 100;
        }
    }

    /**
     * Error information
     */
    public record ProcessingError<T>(
        T item,
        Exception error
    ) {}
}
