package dev.shubham.codeqa.qna;

import dev.shubham.codeqa.qna.dto.QnaRequestDto;
import dev.shubham.codeqa.qna.dto.QnaResponseDto;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/qna")
public class QnaController {

    private final QnaService qnaService;

    public QnaController(QnaService qnaService) {
        this.qnaService = qnaService;
    }

    @PostMapping
    public ResponseEntity<QnaResponseDto> ask(@RequestBody QnaRequestDto qnaRequestDto) {
        String question = qnaRequestDto.getQuestion();

        if (question == null || question.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }

        String answer = qnaService.answer(question);

        return ResponseEntity.ok(new QnaResponseDto(answer, question));
    }
}