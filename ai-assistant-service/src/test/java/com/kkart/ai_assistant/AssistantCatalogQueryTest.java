package com.kkart.ai_assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class AssistantCatalogQueryTest {
    @Test void detectsPhoneCategoryFromNaturalLanguage() {
        assertEquals("MOBILE", AssistantController.inferCategory("Recommend one available smartphone from the catalog"));
    }
    @Test void normalizesGeneralCatalogQueries() {
        assertEquals("samsung galaxy", AssistantController.normalizeSearchTerm("Please find Samsung Galaxy in the catalog"));
    }
}
