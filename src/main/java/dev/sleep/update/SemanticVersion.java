package dev.sleep.update;

public record SemanticVersion(int major,int minor,int patch) implements Comparable<SemanticVersion>{
    public static SemanticVersion parse(String value){String normalized=value.split("-",2)[0];String[] p=normalized.split("\\.");if(p.length!=3)throw new IllegalArgumentException("Invalid version: "+value);return new SemanticVersion(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]));}
    @Override public int compareTo(SemanticVersion o){int x=Integer.compare(major,o.major);if(x!=0)return x;x=Integer.compare(minor,o.minor);return x!=0?x:Integer.compare(patch,o.patch);}
}
