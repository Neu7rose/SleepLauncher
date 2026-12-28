package dev.sleep.auth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sleep.storage.AtomicFiles;
import dev.sleep.storage.JsonSupport;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

public final class AccountRepository {
    private final Path file;private final ObjectMapper mapper=JsonSupport.mapper();
    public AccountRepository(Path config){file=config.resolve("accounts.json");}
    public synchronized List<Account> load()throws IOException{if(!Files.isRegularFile(file))return List.of();try{return List.copyOf(Arrays.asList(mapper.readValue(file.toFile(),Account[].class)));}catch(JsonProcessingException e){
        throw new IOException("O arquivo accounts.json não pôde ser lido. O original foi preservado.");
    }}
    public synchronized void save(List<Account> accounts)throws IOException{Files.createDirectories(file.getParent());Path tmp=file.resolveSibling(file.getFileName()+".tmp");mapper.writerWithDefaultPrettyPrinter().writeValue(tmp.toFile(),accounts);AtomicFiles.force(tmp);AtomicFiles.replace(tmp,file);}
}
