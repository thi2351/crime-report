package com.crime_report.modules.location.controller;

import com.crime_report.testsupport.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class PublicLocationIntegrationTest {

	@Autowired
	private WebApplicationContext webApplicationContext;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
				.apply(springSecurity())
				.build();
	}

	@Test
	void listProvinces_isPublic_andReturnsSeededData() throws Exception {
		mockMvc.perform(get("/api/public/provinces"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[1].name").value("Hồ Chí Minh"))
				.andExpect(jsonPath("$[1].code").value("12"));
	}

	@Test
	void listWards_filtersByProvinceId() throws Exception {
		mockMvc.perform(get("/api/public/wards").param("provinceId", "12"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].name").value("Bến Thành"))
				.andExpect(jsonPath("$[0].code").value("7948"));
	}

	@Test
	void listWards_withoutAuthRequired() throws Exception {
		mockMvc.perform(get("/api/public/wards").param("provinceId", "11"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].name").value("Minh Châu"));
	}

	@Test
	void listCategories_isPublic_andReturnsActiveOnly() throws Exception {
		mockMvc.perform(get("/api/public/categories"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(4))
				.andExpect(jsonPath("$[0].code").exists())
				.andExpect(jsonPath("$[0].name").exists());
	}
}
