package dev.sleep.process;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.function.BiConsumer;

public final class ProcessLogPump {
    public void pump(InputStream input,String stream,BiConsumer<String,String> listener){try(BufferedReader reader=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8))){String line;while((line=reader.readLine())!=null)listener.accept(stream,line);}catch(IOException ignored){}}
}
