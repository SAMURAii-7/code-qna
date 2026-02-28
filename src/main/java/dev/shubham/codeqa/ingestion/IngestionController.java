package dev.shubham.codeqa.ingestion;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/ingest")
public class IngestionController {

    private final IngestionService ingestionService;

    public IngestionController(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> ingest(@RequestBody Map<String, String> request) {
        String path = request.get("path");

        if (path == null || path.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Request body must contain a 'path' field"));
        }

        try {
            int chunksStored = ingestionService.ingest(path);
            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "chunksStored", chunksStored,
                    "path", path
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        } catch (IOException e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Ingestion failed: " + e.getMessage()));
        }
    }
}
