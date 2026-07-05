package com.crime_report.modules.anonymity.config;

import com.crime_report.modules.anonymity.service.AesGcmReporterIdentityEncryptor;
import com.crime_report.modules.anonymity.service.AnonymityProperties;
import com.crime_report.modules.anonymity.service.HmacSubjectLookupKeyDeriver;
import com.crime_report.modules.anonymity.service.ReporterIdentityEncryptor;
import com.crime_report.modules.anonymity.service.StubReporterIdentityEncryptor;
import com.crime_report.modules.anonymity.service.StubSubjectLookupKeyDeriver;
import com.crime_report.modules.anonymity.service.SubjectLookupKeyDeriver;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@EnableConfigurationProperties(AnonymityProperties.class)
public class AnonymityConfig {

	/**
	 * Real encryptor for the demo/production path. Active whenever a DEK is configured
	 * ({@code app.anonymity.dek}). Declared before the stub so {@code @ConditionalOnMissingBean}
	 * suppresses the stub when this bean is registered.
	 */
	@Bean
	@ConditionalOnProperty(prefix = "app.anonymity", name = "dek")
	ReporterIdentityEncryptor aesGcmReporterIdentityEncryptor(AnonymityProperties properties) {
		return new AesGcmReporterIdentityEncryptor(properties);
	}

	/**
	 * Dev/test placeholder — confined to the {@code test} profile and only when no DEK is set.
	 * On any non-test profile without a DEK, neither encryptor bean exists, so the context fails
	 * fast rather than silently using the stub in demo/production.
	 */
	@Bean
	@Profile("test")
	@ConditionalOnMissingBean(ReporterIdentityEncryptor.class)
	ReporterIdentityEncryptor stubReporterIdentityEncryptor() {
		return new StubReporterIdentityEncryptor();
	}

	@Bean
	@ConditionalOnProperty(prefix = "app.anonymity", name = "subject-lookup-pepper")
	SubjectLookupKeyDeriver hmacSubjectLookupKeyDeriver(AnonymityProperties properties) {
		return new HmacSubjectLookupKeyDeriver(properties);
	}

	@Bean
	@Profile("test")
	@ConditionalOnMissingBean(SubjectLookupKeyDeriver.class)
	SubjectLookupKeyDeriver stubSubjectLookupKeyDeriver() {
		return new StubSubjectLookupKeyDeriver();
	}
}
