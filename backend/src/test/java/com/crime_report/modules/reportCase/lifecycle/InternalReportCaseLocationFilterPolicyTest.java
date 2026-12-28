package com.crime_report.modules.reportCase.lifecycle;

import com.crime_report.modules.auth.domain.AccountType;
import com.crime_report.modules.auth.domain.CurrentUser;
import com.crime_report.modules.auth.domain.Jurisdiction;
import com.crime_report.modules.location.docentities.repository.LocationJdbcRepository;
import com.crime_report.modules.location.webmodels.ProvinceItem;
import com.crime_report.modules.location.webmodels.WardItem;
import com.crime_report.shared.exception.ValidatorException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InternalReportCaseLocationFilterPolicyTest {

	private static final ProvinceItem PROVINCE_12 = new ProvinceItem(12, "Hồ Chí Minh", "12", "city");
	private static final WardItem WARD_7948 = new WardItem(7948, "Bến Thành", "7948", "ben-thanh", "ward");

	@Mock
	private LocationJdbcRepository locationRepository;

	private InternalReportCaseLocationFilterPolicy policy;

	@BeforeEach
	void setUp() {
		policy = new InternalReportCaseLocationFilterPolicy(locationRepository);
	}

	@Test
	void wardOfficerCanFilterOwnWard() {
		when(locationRepository.findProvinceByCode("12")).thenReturn(Optional.of(PROVINCE_12));
		when(locationRepository.findWardByCodeInProvince("7948", "12")).thenReturn(Optional.of(WARD_7948));

		var result = policy.validateAndNormalize(wardOfficer(), "12", "7948");

		assertThat(result.provinceCode()).isEqualTo("12");
		assertThat(result.wardCode()).isEqualTo("7948");
	}

	@Test
	void wardOfficerCannotFilterOtherProvince() {
		when(locationRepository.findProvinceByCode("11")).thenReturn(Optional.of(new ProvinceItem(11, "Other", "11", "province")));

		assertThatThrownBy(() -> policy.validateAndNormalize(wardOfficer(), "11", null))
				.isInstanceOf(ValidatorException.class);
	}

	@Test
	void provinceCommanderCanFilterWardInProvince() {
		when(locationRepository.findProvinceByCode("12")).thenReturn(Optional.of(PROVINCE_12));
		when(locationRepository.findWardByCodeInProvince("2572", "12"))
				.thenReturn(Optional.of(new WardItem(2572, "Bàn Cờ", "2572", "ban-co", "ward")));

		var result = policy.validateAndNormalize(provinceCommander(), "12", "2572");

		assertThat(result.wardCode()).isEqualTo("2572");
	}

	@Test
	void wardRequiresProvince() {
		assertThatThrownBy(() -> policy.validateAndNormalize(wardOfficer(), null, "7948"))
				.isInstanceOf(ValidatorException.class);
	}

	private static CurrentUser wardOfficer() {
		return new CurrentUser(
				UUID.randomUUID(),
				"officer.demo",
				com.crime_report.modules.auth.domain.AccountType.INTERNAL,
				List.of(),
				List.of(new Jurisdiction("WARD", "12", null, "7948", UUID.randomUUID())));
	}

	private static CurrentUser provinceCommander() {
		return new CurrentUser(
				UUID.randomUUID(),
				"commander.province.demo",
				com.crime_report.modules.auth.domain.AccountType.INTERNAL,
				List.of(),
				List.of(new Jurisdiction("PROVINCE", "12", null, null, UUID.randomUUID())));
	}
}
