package com.crime_report.modules.location.controller;

import com.crime_report.testsupport.AbstractPostgresIntegrationTest;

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

class PublicLocationIntegrationTest extends AbstractPostgresIntegrationTest {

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
				.andExpect(jsonPath("$[?(@.code=='12')].name").value(org.hamcrest.Matchers.hasItem("Hồ Chí Minh")));
	}

	@Test
	void listWards_filtersByProvinceId() throws Exception {
		mockMvc.perform(get("/api/public/wards").param("provinceId", "12"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.code=='7948')].name").value(org.hamcrest.Matchers.hasItem("Bến Thành")));
	}

	@Test
	void listWards_withoutAuthRequired() throws Exception {
		mockMvc.perform(get("/api/public/wards").param("provinceId", "11"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.name=='Minh Châu')]").isNotEmpty());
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
