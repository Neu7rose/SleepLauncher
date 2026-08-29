package dev.sleep.process;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PlaceholderResolver {
    private static final Pattern PATTERN=Pattern.compile("\\$\\{([A-Za-z0-9_]+)}");
    public String resolve(String source,Map<String,String> values){Matcher matcher=PATTERN.matcher(source);StringBuilder out=new StringBuilder();while(matcher.find()){String key=matcher.group(1);String value=values.get(key);if(value==null)throw new IllegalArgumentException("Unresolved Minecraft placeholder: "+key);matcher.appendReplacement(out,Matcher.quoteReplacement(value));}matcher.appendTail(out);return out.toString();}
}
