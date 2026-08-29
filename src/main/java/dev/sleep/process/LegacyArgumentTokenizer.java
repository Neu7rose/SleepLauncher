package dev.sleep.process;

import java.util.ArrayList;
import java.util.List;

public final class LegacyArgumentTokenizer {
    public List<String> tokenize(String source){List<String> result=new ArrayList<>();StringBuilder current=new StringBuilder();boolean quoted=false;char quote=0;for(int i=0;i<source.length();i++){char c=source.charAt(i);if(quoted&&c==quote){quoted=false;continue;}if(!quoted&&(c=='\"'||c=='\'')){quoted=true;quote=c;continue;}if(Character.isWhitespace(c)&&!quoted){flush(result,current);continue;}current.append(c);}if(quoted)throw new IllegalArgumentException("Unterminated quoted argument");flush(result,current);return List.copyOf(result);}private void flush(List<String> result,StringBuilder current){if(!current.isEmpty()){result.add(current.toString());current.setLength(0);}}
}
