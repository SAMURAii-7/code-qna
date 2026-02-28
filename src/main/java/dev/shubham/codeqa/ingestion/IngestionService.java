package dev.shubham.codeqa.ingestion;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

@Getter
@Slf4j
@Service
public class IngestionService {

    private static final int CHUNK_SIZE = 2000;
    private static final int CHUNK_OVERLAP = 200;

    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of(
            ".java", ".js", ".ts", ".jsx", ".tsx",
            ".py", ".yml", ".yaml", ".properties",
            ".json", ".html", ".css"
    );

    private static final Set<String> EXCLUDED_DIRECTORIES = Set.of(
            "target", "build", "node_modules",
            "dist", "__pycache__", ".venv"
    );

    private final VectorStore vectorStore;

    public IngestionService(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public int ingest(String projectPath) throws IOException {
        Path root = Paths.get(projectPath);

        if (!Files.isDirectory(root)) {
            throw new IllegalArgumentException("Not a directory: " + projectPath);
        }

        log.info("Starting ingestion: {}", root.toAbsolutePath());

        List<Document> documents = new ArrayList<>();

        try (Stream<Path> paths = Files.walk(root)) {
            paths
                    .filter(Files::isRegularFile)
                    .filter(p -> SUPPORTED_EXTENSIONS.stream()
                            .anyMatch(ext -> p.toString().endsWith(ext)))
                    .filter(p -> EXCLUDED_DIRECTORIES.stream()
                            .noneMatch(dir -> StreamSupport
                                    .stream(p.spliterator(), false)
                                    .anyMatch(part -> part.toString().equals(dir))))
                    .forEach(file -> {
                        try {
                            List<Document> chunks = chunkFile(file, root);
                            documents.addAll(chunks);
                            log.debug("{} → {} chunks", file.getFileName(), chunks.size());
                        } catch (IOException e) {
                            log.warn("Skipping unreadable file: {}", file, e);
                        }
                    });
        }

        log.info("Embedding and storing {} chunks...", documents.size());
        vectorStore.add(documents);

        log.info("Ingestion complete. {} chunks stored.", documents.size());
        return documents.size();
    }

    private List<Document> chunkFile(Path file, Path projectRoot) throws IOException {
        String content = Files.readString(file);
        String relativePath = projectRoot.relativize(file).toString();

        List<Document> chunks = new ArrayList<>();
        int start = 0;
        int chunkIndex = 0;

        while (start < content.length()) {
            int end = Math.min(start + CHUNK_SIZE, content.length());

            if (end < content.length()) {
                int lastNewline = content.lastIndexOf('\n', end);
                if (lastNewline > start + (CHUNK_SIZE / 2)) {
                    end = lastNewline + 1;
                }
            }

            String chunkText = content.substring(start, end);

            Map<String, Object> metadata = Map.of(
                    "source", relativePath,
                    "chunkIndex", chunkIndex,
                    "startChar", start
            );

            chunks.add(new Document(chunkText, metadata));
            start += (CHUNK_SIZE - CHUNK_OVERLAP);
            chunkIndex++;
        }

        return chunks;
    }
}