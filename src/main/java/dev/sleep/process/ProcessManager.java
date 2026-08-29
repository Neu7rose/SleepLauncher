package dev.sleep.process;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class ProcessManager {
    private final ConcurrentHashMap<String,GameProcess> processes=new ConcurrentHashMap<>();
    public void register(GameProcess process){GameProcess previous=processes.putIfAbsent(process.instanceId(),process);if(previous!=null&&previous.running())throw new IllegalStateException("Instance is already running");if(previous!=null)processes.put(process.instanceId(),process);}
    public Optional<GameProcess> get(String id){GameProcess p=processes.get(id);return p!=null&&p.running()?Optional.of(p):Optional.empty();}
    public void remove(String id){processes.remove(id);}
}
