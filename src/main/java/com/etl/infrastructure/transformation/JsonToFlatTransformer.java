package com.etl.infrastructure.transformation;

import com.etl.core.contract.Transformer;
import com.etl.core.model.DataRecord;
import com.etl.core.model.RecordMetadata;
import com.etl.core.model.TransformedData;
import com.etl.core.model.TransformationMetadata;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Transformer that converts JSON to flat structure.
 * Implements the Transformer contract for pluggability.
 */
public class JsonToFlatTransformer implements Transformer {

    private final JsonFlattener flattener;
    private final boolean extractNestedArrays;

    public JsonToFlatTransformer(ObjectMapper objectMapper, boolean extractNestedArrays) {
        this.flattener = new JsonFlattener(objectMapper);
        this.extractNestedArrays = extractNestedArrays;
    }

    public JsonToFlatTransformer(ObjectMapper objectMapper) {
        this(objectMapper, false);
    }

    @Override
    public TransformedData transform(DataRecord record) throws TransformationException {
        Instant start = Instant.now();

        try {
            if (extractNestedArrays) {
                return transformWithNestedArrays(record);
            } else {
                return transformFlat(record);
            }
        } catch (Exception e) {
            throw new TransformationException("Failed to transform record: " + record.recordKey(), e);
        }
    }

    private TransformedData transformFlat(DataRecord record) throws Exception {
        List<Map<String, Object>> rows = flattener.flattenToRows(record.jsonData());

        var metadata = TransformationMetadata.start()
            .complete(rows.size(), 0);

        return new TransformedData(
            record.metadata().tableName() != null ? record.metadata().tableName() : "data",
            rows,
            Map.of(),
            metadata
        );
    }

    private TransformedData transformWithNestedArrays(DataRecord record) throws Exception {
        var extracted = flattener.extractNestedArrays(record.jsonData());

        // Convert nested arrays to TransformedData
        Map<String, List<TransformedData>> nestedData = extracted.arrays().entrySet().stream()
            .collect(java.util.stream.Collectors.toMap(
                Map.Entry::getKey,
                entry -> List.of(TransformedData.of(entry.getKey(), entry.getValue()))
            ));

        var metadata = TransformationMetadata.start()
            .complete(1, 0);

        return new TransformedData(
            record.metadata().tableName() != null ? record.metadata().tableName() : "data",
            List.of(extracted.mainRow()),
            nestedData,
            metadata
        );
    }
}
