package dev.sleep.storage;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

public final class JsonSupport {
    private static final ObjectMapper MAPPER = create();

    private JsonSupport() {}

    private static ObjectMapper create() {
        ObjectMapper mapper = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
        mapper.findAndRegisterModules();
        return mapper;
    }

    public static ObjectMapper mapper() { return MAPPER; }
}
