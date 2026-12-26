package com.nexops.ai;

import com.nexops.common.Result;
import com.nexops.limit.RateLimit;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

@Tag(name = "AIOps 智能运维助手")
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiCopilotController {

    private final AiCopilotService aiCopilotService;

    @Operation(summary = "查看 AI 运维助手引擎状态与已注册工具")
    @GetMapping("/status")
    public Result<Map<String, Object>> status() {
        return Result.ok(aiCopilotService.getStatus());
    }

    @Operation(summary = "SSE 流式智能问答 / 工单诊断（RAG + Tool Calling）")
    @RateLimit(keyPrefix = "ai_chat", seconds = 60, maxCount = 30, message = "AI 提问过于频繁，请稍后再试")
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(@RequestBody Map<String, Object> body) {
        String question = body != null && body.get("question") != null ? String.valueOf(body.get("question")) : "";
        Long ticketId = null;
        if (body != null && body.get("ticketId") != null && !String.valueOf(body.get("ticketId")).isEmpty()) {
            ticketId = Long.valueOf(String.valueOf(body.get("ticketId")));
        }
        return aiCopilotService.streamChat(question, ticketId);
    }
}
