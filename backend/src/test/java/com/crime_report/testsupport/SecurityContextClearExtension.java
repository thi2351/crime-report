package com.crime_report.testsupport;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

public class SecurityContextClearExtension implements AfterEachCallback {

	@Override
	public void afterEach(ExtensionContext context) {
		TestSecurityContext.clear();
	}
}
