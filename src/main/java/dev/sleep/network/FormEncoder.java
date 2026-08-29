package dev.sleep.network;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.stream.Collectors;

public final class FormEncoder {
    private FormEncoder() {}
    public static String encode(Map<String,String> values) {
        return values.entrySet().stream().map(entry -> enc(entry.getKey()) + "=" + enc(entry.getValue())).collect(Collectors.joining("&"));
    }
    private static String enc(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
}
