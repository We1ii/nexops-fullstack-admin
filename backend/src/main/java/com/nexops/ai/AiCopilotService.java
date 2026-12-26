package com.nexops.ai;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

public interface AiCopilotService {

    Map<String, Object> getStatus();

    SseEmitter streamChat(String question, Long ticketId);
}
