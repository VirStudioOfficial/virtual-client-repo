package dev.virtualclient.update;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Runs in its own Java process: waits for the game to close, then puts the new jar in place of the old one. */
public final class Swap {
    public static void main(String[] args) throws Exception {
        long pid = Long.parseLong(args[0]);
        Path old = Path.of(args[1]), pending = Path.of(args[2]), target = Path.of(args[3]);
        var game = ProcessHandle.of(pid);
        if (game.isPresent()) game.get().onExit().get();
        for (int i = 0; i < 60; i++) {
            try {
                Files.deleteIfExists(old);
                Files.move(pending, target, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (java.io.IOException e) {
                Thread.sleep(500);
            }
        }
    }
}
