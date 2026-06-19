package com.crime_report.modules.reportCase.service;

import com.crime_report.modules.reportCase.docEntities.repository.ReportCaseJdbcRepository;
import org.springframework.stereotype.Service;

import java.util.function.Function;

/**
 * Inserts {@code report_cases} rows with case-code collision retry.
 *
 * <p>Uses {@code INSERT ... ON CONFLICT (case_code) DO NOTHING RETURNING case_code} so a
 * duplicate code does not throw and does not abort the outer submit transaction on PostgreSQL.
 */
@Service
public class ReportCaseInsertService {

	private static final int MAX_CASE_CODE_RETRIES = 5;

	private final ReportCaseJdbcRepository reportCaseRepository;
	private final CaseCodeGenerator caseCodeGenerator;

	public ReportCaseInsertService(
			ReportCaseJdbcRepository reportCaseRepository,
			CaseCodeGenerator caseCodeGenerator) {
		this.reportCaseRepository = reportCaseRepository;
		this.caseCodeGenerator = caseCodeGenerator;
	}

	public String insertWithUniqueCaseCode(
			Function<String, ReportCaseJdbcRepository.NewReportCase> rowFactory) {
		for (int attempt = 1; attempt <= MAX_CASE_CODE_RETRIES; attempt++) {
			String caseCode = caseCodeGenerator.nextCaseCode();
			var insertedCode = reportCaseRepository.insertIfCaseCodeNotExists(rowFactory.apply(caseCode));
			if (insertedCode.isPresent()) {
				return insertedCode.get();
			}
		}
		throw new IllegalStateException("Failed to insert report case with a unique case code");
	}
}
