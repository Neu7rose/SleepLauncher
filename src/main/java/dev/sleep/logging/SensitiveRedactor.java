package dev.sleep.logging;

import java.util.ArrayList;
import java.util.List;

public final class SensitiveRedactor {
    private final List<String> secrets=new ArrayList<>();
    public SensitiveRedactor addSecret(String value){if(value!=null&&!value.isBlank())secrets.add(value);return this;}
    public String sanitize(String input){if(input==null)return null;String result=input;for(String secret:secrets)result=result.replace(secret,"<redacted>");result=result.replaceAll("(?i)(access[_ ]?token|refresh[_ ]?token|identityToken|RpsTicket)[\\s\":=]+[^\\s\",}]+","$1=<redacted>");return result;}
}
