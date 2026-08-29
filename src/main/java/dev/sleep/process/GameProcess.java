package dev.sleep.process;

import java.time.Instant;

public record GameProcess(String instanceId,long pid,Process process,Instant startedAt) { public boolean running(){return process.isAlive();} }
