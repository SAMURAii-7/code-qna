package dev.shubham.codeqa.ingestion.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class IngestionResponseDto {
    private String status;
    private int chunksStored;
    private String path;
}
