package service;

import java.io.IOException;
import java.nio.file.Path;

/** The original storage: a small tab-separated text file. Needs no libraries. */
public class TextFileStore implements SongStore {
    private final Path file;

    public TextFileStore(Path file) {
        this.file = file;
    }

    @Override
    public void save(MusicService svc) throws IOException {
        PersistenceService.save(svc, file);
    }

    @Override
    public boolean load(MusicService svc) {
        return PersistenceService.load(svc, file);
    }

    @Override
    public String description() {
        return "Text file";
    }

    public Path file() {
        return file;
    }
}
