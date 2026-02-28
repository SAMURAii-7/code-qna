package dev.shubham.codeqa.qna;

import dev.shubham.codeqa.ingestion.IngestionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class QnaService {

    // How many chunks to retrieve from the vector store per question.
    // 4 is a good starting point — enough context without overloading the prompt.
    private static final int TOP_K = 4;

    private final IngestionService ingestionService;
    private final ChatClient chatClient;

    public QnaService(IngestionService ingestionService, ChatClient.Builder chatClientBuilder) {
        this.ingestionService = ingestionService;
        // ChatClient is Spring AI's fluent interface for talking to the LLM.
        // We build it here from the autoconfigured builder that Spring AI provides.
        this.chatClient = chatClientBuilder.build();
    }

    /**
     * Answer a natural language question about the ingested codebase.
     *
     * @param question the user's question
     * @return the LLM's answer grounded in the retrieved code chunks
     */
    public String answer(String question) {

        // Step 1: Similarity search
        // Spring AI embeds the question using nomic-embed-text (same model used during
        // ingestion — critical that it's the same, so vectors are in the same space),
        // then finds the TOP_K chunks whose vectors are closest to the question vector.
        List<Document> relevantChunks = ingestionService.getVectorStore()
                        .similaritySearch(
                                SearchRequest.builder()
                                        .query(question)
                                        .topK(TOP_K)
                                        .build()
                        );

        if (relevantChunks.isEmpty()) {
            return "I couldn't find any relevant code for that question. " +
                    "Make sure you have ingested the project first.";
        }

        // Log which source files were retrieved — useful for debugging retrieval quality
        relevantChunks.forEach(doc ->
                log.debug("Retrieved chunk from: {} (chunk {})",
                        doc.getMetadata().get("source"),
                        doc.getMetadata().get("chunkIndex"))
        );

        // Step 2: Build the context string
        // Concatenate the retrieved chunks into one block of text.
        // We also include the source file name so the LLM can reference it in its answer.
        String context = relevantChunks.stream()
                .map(doc -> "// Source: " + doc.getMetadata().get("source") + "\n"
                        + doc.getText())
                .collect(Collectors.joining("\n\n---\n\n"));

        // Step 3: Prompt assembly
        // This is the RAG prompt — we give the LLM the retrieved code as context
        // and instruct it to answer only from that context.
        // "Grounded" means the answer is anchored to real code, not the LLM hallucinating.
        String prompt = """
            You are an expert developer assistant analyzing a specific codebase.
            You will be given relevant code snippets and a question.
            
            Follow these rules when answering:
            1. Base your answer primarily on the provided code context
            2. If the question requires general programming knowledge to give a complete \
            answer, you may use that knowledge but clearly distinguish it from what you \
            observed in the code — for example, say "Based on the code..." for observations \
            and "Generally speaking..." or "As a best practice..." for outside knowledge
            3. If something is not present in the code context AND you have no relevant \
            general knowledge, say so clearly
            4. Always reference specific class or method names from the context where relevant
            
            CODE CONTEXT:
            %s
            
            QUESTION:
            %s
            """.formatted(context, question);

        log.info("Sending prompt to LLM with {} chunks as context", relevantChunks.size());

        // Step 4: Send to qwen2.5-coder:7b and return the response
        return chatClient.prompt()
                .user(prompt)
                .call()
                .content();
    }
}
