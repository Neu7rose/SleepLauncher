package dev.sleep.minecraft.install;

public record MavenCoordinate(String group, String artifact, String version, String classifier, String extension) {
    public static MavenCoordinate parse(String value) {
        String coordinate=value; String extension="jar"; int at=value.indexOf('@'); if(at>=0){coordinate=value.substring(0,at);extension=value.substring(at+1);} String[] p=coordinate.split(":");
        if(p.length<3||p.length>4) throw new IllegalArgumentException("Invalid Maven coordinate: "+value);
        for(String item:p) if(!item.matches("[A-Za-z0-9_.+\\-]+")) throw new IllegalArgumentException("Unsafe Maven coordinate: "+value);
        return new MavenCoordinate(p[0],p[1],p[2],p.length==4?p[3]:null,extension);
    }
    public String path(){String file=artifact+"-"+version+(classifier==null?"":"-"+classifier)+"."+extension;return group.replace('.','/')+"/"+artifact+"/"+version+"/"+file;}
}
