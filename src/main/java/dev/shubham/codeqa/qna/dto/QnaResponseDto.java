package dev.shubham.codeqa.qna.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class QnaResponseDto {
    private String question;
    private String answer;
}
