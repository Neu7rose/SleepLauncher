package dev.sleep.security;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Crypt32Util;
import com.sun.jna.platform.win32.WinCrypt;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import dev.sleep.storage.AtomicFiles;
import java.util.Arrays;
import java.util.Optional;

public final class WindowsDpapiCredentialStore implements CredentialStore {
    private final Path root;
    public WindowsDpapiCredentialStore(Path root){this.root=root.toAbsolutePath().normalize();}
    @Override
    public void store(String id, byte[] data) throws IOException {
        requireWindows();
        Path file = file(id);
        Files.createDirectories(root);
        Path temp = Files.createTempFile(root, "credential-", ".tmp");
        byte[] encrypted = null;
        try {
            encrypted = Crypt32Util.cryptProtectData(data, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN);
            Files.write(temp, encrypted);
            AtomicFiles.force(temp);
            AtomicFiles.replace(temp, file);
        } catch (RuntimeException e) {
            throw new IOException("DPAPI failed to protect credentials", e);
        } finally {
            if (encrypted != null) Arrays.fill(encrypted, (byte) 0);
            Files.deleteIfExists(temp);
        }
    }
    @Override public Optional<byte[]> load(String id)throws IOException{requireWindows();Path file=file(id);if(!Files.isRegularFile(file))return Optional.empty();byte[] encrypted=Files.readAllBytes(file);try{return Optional.of(Crypt32Util.cryptUnprotectData(encrypted, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN));}catch(RuntimeException e){throw new IOException("DPAPI failed to unprotect credentials",e);}finally{Arrays.fill(encrypted,(byte)0);}}
    @Override public void remove(String id)throws IOException{Files.deleteIfExists(file(id));}
    private Path file(String id){if(id==null||!id.matches("[0-9a-fA-F-]{36}"))throw new IllegalArgumentException("Invalid account id");Path p=root.resolve(id+".cred").normalize();if(!p.startsWith(root))throw new SecurityException("Credential path escaped root");return p;}
    private void requireWindows()throws IOException{if(!Platform.isWindows())throw new IOException("DPAPI credential storage is available only on Windows");}
}
