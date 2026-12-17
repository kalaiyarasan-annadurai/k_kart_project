package com.kkart.ai_assistant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.springframework.boot.test.context.SpringBootTest;
@SpringBootTest(properties={"eureka.client.enabled=false"}) class AiAssistantApplicationTests { @Autowired AssistantController assistant; @Test void contextLoads() {} @Test void reportsMissingProviderKeyWithoutCallingExternalServices() { var error=assertThrows(ResponseStatusException.class,()->assistant.chat(new AssistantController.ChatRequest("phone"))); assertEquals(503,error.getStatusCode().value()); } }
