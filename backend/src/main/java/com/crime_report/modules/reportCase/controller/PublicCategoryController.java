package com.crime_report.modules.reportCase.controller;

import com.crime_report.modules.reportCase.docEntities.CrimeCategoryEntity;
import com.crime_report.modules.reportCase.docEntities.repository.CrimeCategoryJpaRepository;
import com.crime_report.modules.reportCase.webModels.PublicCategoryItem;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/public")
public class PublicCategoryController {

	private final CrimeCategoryJpaRepository categoryRepository;

	public PublicCategoryController(CrimeCategoryJpaRepository categoryRepository) {
		this.categoryRepository = categoryRepository;
	}

	@GetMapping("/categories")
	public List<PublicCategoryItem> listActiveCategories() {
		return categoryRepository.findAllByDeletedAtIsNull().stream()
				.filter(CrimeCategoryEntity::isActive)
				.map(c -> new PublicCategoryItem(c.getCode(), c.getName()))
				.sorted(Comparator.comparing(PublicCategoryItem::name))
				.toList();
	}
}
