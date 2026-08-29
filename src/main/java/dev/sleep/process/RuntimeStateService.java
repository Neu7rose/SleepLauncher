package dev.sleep.process;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

public final class RuntimeStateService {
    private final Map<String,RuntimeState> states=new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<BiConsumer<String,RuntimeState>> listeners=new CopyOnWriteArrayList<>();
    public RuntimeState state(String id){return states.getOrDefault(id,RuntimeState.STOPPED);}
    public void set(String id,RuntimeState state){states.put(id,state);listeners.forEach(l->l.accept(id,state));}
    public void addListener(BiConsumer<String,RuntimeState> listener){listeners.add(listener);}public void removeListener(BiConsumer<String,RuntimeState> listener){listeners.remove(listener);}
}
