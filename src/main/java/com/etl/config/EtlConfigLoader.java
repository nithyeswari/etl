package com.etl.config;

import com.etl.config.model.DataDictionary;
import com.etl.config.model.TableConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads ETL configuration from YAML files.
 */
@Component
@Slf4j
public class EtlConfigLoader {

    private Map<String, TableConfig> tableConfigs = new HashMap<>();
    private DataDictionary dataDictionary;

    private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());

    @PostConstruct
    public void loadConfigurations() {
        try {
            loadTableConfigs();
            loadDataDictionary();
            log.info("Loaded {} table configurations", tableConfigs.size());
        } catch (IOException e) {
            log.error("Failed to load ETL configurations", e);
            throw new RuntimeException("Failed to load ETL configurations", e);
        }
    }

    private void loadTableConfigs() throws IOException {
        ClassPathResource resource = new ClassPathResource("etl-config.yml");

        if (!resource.exists()) {
            log.warn("etl-config.yml not found, using default configuration");
            return;
        }

        Map<String, Object> config = yamlMapper.readValue(
            resource.getInputStream(),
            Map.class
        );

        List<Map<String, Object>> tables = (List<Map<String, Object>>) config.get("tables");

        if (tables != null) {
            for (Map<String, Object> tableMap : tables) {
                TableConfig tableConfig = yamlMapper.convertValue(tableMap, TableConfig.class);
                tableConfigs.put(tableConfig.getSourceTable(), tableConfig);
                log.debug("Loaded configuration for table: {}", tableConfig.getSourceTable());
            }
        }
    }

    private void loadDataDictionary() throws IOException {
        ClassPathResource resource = new ClassPathResource("data-dictionary.yml");

        if (!resource.exists()) {
            log.warn("data-dictionary.yml not found, using defaults");
            return;
        }

        dataDictionary = yamlMapper.readValue(
            resource.getInputStream(),
            DataDictionary.class
        );

        log.info("Loaded data dictionary with {} data types and {} transformations",
            dataDictionary.getDataTypes() != null ? dataDictionary.getDataTypes().size() : 0,
            dataDictionary.getTransformations() != null ? dataDictionary.getTransformations().size() : 0
        );
    }

    public TableConfig getTableConfig(String tableName) {
        return tableConfigs.get(tableName);
    }

    public Map<String, TableConfig> getAllTableConfigs() {
        return new HashMap<>(tableConfigs);
    }

    public DataDictionary getDataDictionary() {
        return dataDictionary;
    }

    public DataDictionary.DataType getDataType(String typeName) {
        if (dataDictionary == null || dataDictionary.getDataTypes() == null) {
            return null;
        }
        return dataDictionary.getDataTypes().get(typeName);
    }

    public DataDictionary.Transformation getTransformation(String transformationName) {
        if (dataDictionary == null || dataDictionary.getTransformations() == null) {
            return null;
        }
        return dataDictionary.getTransformations().get(transformationName);
    }
}
