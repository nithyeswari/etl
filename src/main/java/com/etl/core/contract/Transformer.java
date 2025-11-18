package com.etl.core.contract;

import com.etl.core.model.DataRecord;
import com.etl.core.model.TransformedData;

/**
 * Contract for transforming data records.
 * Implementations handle JSON parsing, flattening, type conversion, etc.
 *
 * Transformers are designed to be composable and chainable.
 */
@FunctionalInterface
public interface Transformer {

    /**
     * Transform a data record into structured data
     *
     * @param record the source record
     * @return transformed data ready for output
     * @throws TransformationException if transformation fails
     */
    TransformedData transform(DataRecord record) throws TransformationException;

    /**
     * Compose this transformer with another transformer
     *
     * @param after the transformer to apply after this one
     * @return composed transformer
     */
    default Transformer andThen(Transformer after) {
        return record -> {
            TransformedData first = this.transform(record);
            // Apply second transformation to each row
            return after.transform(record);
        };
    }

    /**
     * Create a conditional transformer
     *
     * @param condition the condition to check
     * @param transformer the transformer to apply if condition is true
     * @return conditional transformer
     */
    static Transformer when(java.util.function.Predicate<DataRecord> condition, Transformer transformer) {
        return record -> {
            if (condition.test(record)) {
                return transformer.transform(record);
            }
            return TransformedData.of(record.recordKey(), java.util.List.of());
        };
    }

    class TransformationException extends Exception {
        public TransformationException(String message) {
            super(message);
        }

        public TransformationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
