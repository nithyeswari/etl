package com.etl.infrastructure.transformation;

import com.etl.core.contract.Transformer;
import com.etl.core.model.DataRecord;
import com.etl.core.model.TransformedData;

import java.util.ArrayList;
import java.util.List;

/**
 * Chain of transformers that execute in sequence.
 * Demonstrates composability of transformers.
 */
public class TransformerChain implements Transformer {

    private final List<Transformer> transformers;

    private TransformerChain(List<Transformer> transformers) {
        this.transformers = List.copyOf(transformers);
    }

    @Override
    public TransformedData transform(DataRecord record) throws TransformationException {
        TransformedData result = null;

        for (Transformer transformer : transformers) {
            result = transformer.transform(record);
            // Could potentially pass result to next transformer if needed
        }

        return result;
    }

    /**
     * Builder for creating transformer chains
     */
    public static class Builder {
        private final List<Transformer> transformers = new ArrayList<>();

        public Builder add(Transformer transformer) {
            transformers.add(transformer);
            return this;
        }

        public Builder addAll(List<Transformer> transformers) {
            this.transformers.addAll(transformers);
            return this;
        }

        public TransformerChain build() {
            if (transformers.isEmpty()) {
                throw new IllegalStateException("At least one transformer is required");
            }
            return new TransformerChain(transformers);
        }
    }

    public static Builder builder() {
        return new Builder();
    }
}
