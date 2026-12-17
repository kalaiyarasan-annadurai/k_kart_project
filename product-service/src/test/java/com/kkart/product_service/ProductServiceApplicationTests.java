package com.kkart.product_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest(properties = {"app.jwt.secret=test-only-app-jwt-secret-32-bytes-minimum-000", "app.service-api-key=test-only-service-api-key-secret-value-32-plus"})
class ProductServiceApplicationTests {

	@Autowired MockMvc mvc;

	@Test void contextLoads() {}

	@Test void protectedRouteRejectsAnonymousRequest() throws Exception {
		mvc.perform(post("/api/v1/products")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/v1/products/reviews/mine")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/v1/products/1/reviews/eligibility")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/v1/products/1/reviews")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/v1/products/1/reviews/1/replies")).andExpect(status().isUnauthorized());
	}

}
