package com.crime_report.modules.dispatch.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Random;

@Configuration
public class DispatchConfig {

	@Bean
	Random dispatchRandom() {
		return new Random();
	}
}
