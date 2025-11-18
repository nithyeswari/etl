package com.etl.infrastructure.transformation;

import com.etl.core.contract.Transformer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/**
 * Factory for creating transformer instances.
 * Provides pluggability for different transformation strategies.
 */
@Component
public class TransformerFactory {

    private final ObjectMapper objectMapper;

    public TransformerFactory(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * Create a JSON to flat transformer
     */
    public Transformer createJsonToFlatTransformer() {
        return new JsonToFlatTransformer(objectMapper, false);
    }

    /**
     * Create a JSON transformer with nested array extraction
     */
    public Transformer createJsonTransformerWithNestedArrays() {
        return new JsonToFlatTransformer(objectMapper, true);
    }

    /**
     * Create a transformer chain
     */
    public TransformerChain.Builder chainBuilder() {
        return TransformerChain.builder();
    }

    /**
     * Create a custom transformer from configuration
     */
    public Transformer createFromConfig(TransformerConfig config) {
        return switch (config.type()) {
            case FLAT -> new JsonToFlatTransformer(objectMapper, false);
            case NESTED_ARRAYS -> new JsonToFlatTransformer(objectMapper, true);
            case CUSTOM -> throw new UnsupportedOperationException("Custom transformers not yet supported");
        };
    }

    /**
     * Configuration for transformer creation
     */
    public record TransformerConfig(
        TransformerType type,
        String delimiter,
        int maxDepth,
        boolean preserveTypes
    ) {
        public static TransformerConfig defaults() {
            return new TransformerConfig(TransformerType.FLAT, "_", 10, true);
        }
    }

    public enum TransformerType {
        FLAT,
        NESTED_ARRAYS,
        CUSTOM
    }
}
