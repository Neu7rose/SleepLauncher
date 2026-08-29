package dev.sleep.mods.modrinth;

public enum ModrinthContentType {
    MOD("mod", "Mods", "mods", "mod"),
    RESOURCE_PACK("resourcepack", "Resource packs", "resourcepacks", "resource pack"),
    SHADER("shader", "Shaders", "shaderpacks", "shader");

    private final String apiName;
    private final String displayName;
    private final String directoryName;
    private final String singularName;

    ModrinthContentType(String apiName, String displayName, String directoryName, String singularName) {
        this.apiName = apiName;
        this.displayName = displayName;
        this.directoryName = directoryName;
        this.singularName = singularName;
    }

    public String apiName() { return apiName; }
    public String displayName() { return displayName; }
    public String directoryName() { return directoryName; }
    public String singularName() { return singularName; }
}
