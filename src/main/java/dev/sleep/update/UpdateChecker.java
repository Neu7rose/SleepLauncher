package dev.sleep.update;

public final class UpdateChecker {
    public enum State { UP_TO_DATE, AVAILABLE, REQUIRED }
    public State check(String current,UpdateManifest manifest){SemanticVersion c=SemanticVersion.parse(current),remote=SemanticVersion.parse(manifest.version());if(remote.compareTo(c)<=0)return State.UP_TO_DATE;SemanticVersion minimum=SemanticVersion.parse(manifest.minimumLauncherVersion());return c.compareTo(minimum)<0?State.REQUIRED:State.AVAILABLE;}
}
