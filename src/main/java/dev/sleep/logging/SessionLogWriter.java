package dev.sleep.logging;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

public final class SessionLogWriter implements AutoCloseable {
    private final BufferedWriter writer;private final SensitiveRedactor redactor;
    public SessionLogWriter(Path file,SensitiveRedactor redactor)throws IOException{Files.createDirectories(file.getParent());this.writer=Files.newBufferedWriter(file,StandardCharsets.UTF_8,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE);this.redactor=redactor;}
    public synchronized void line(String stream,String value){try{writer.write(Instant.now()+" ["+stream+"] "+redactor.sanitize(value));writer.newLine();writer.flush();}catch(IOException ignored){}}
    @Override public synchronized void close(){try{writer.close();}catch(IOException ignored){}}
}
