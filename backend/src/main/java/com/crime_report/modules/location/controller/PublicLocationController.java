package com.crime_report.modules.location.controller;

import com.crime_report.modules.location.docentities.repository.LocationJdbcRepository;
import com.crime_report.modules.location.webmodels.ProvinceItem;
import com.crime_report.modules.location.webmodels.WardItem;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicLocationController {

	private final LocationJdbcRepository locationRepository;

	public PublicLocationController(LocationJdbcRepository locationRepository) {
		this.locationRepository = locationRepository;
	}

	@GetMapping("/provinces")
	public List<ProvinceItem> listProvinces() {
		return locationRepository.listProvinces();
	}

	@GetMapping("/wards")
	public List<WardItem> listWards(@RequestParam int provinceId) {
		return locationRepository.listWardsByProvinceId(provinceId);
	}
}
