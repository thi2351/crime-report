package com.crime_report.modules.reportCase.category;

import com.crime_report.modules.reportCase.category.CreateCrimeCategoryCommand;
import com.crime_report.modules.reportCase.category.CreateCrimeCategoryHandler;
import com.crime_report.modules.reportCase.category.DeactivateCrimeCategoryCommand;
import com.crime_report.modules.reportCase.category.DeactivateCrimeCategoryHandler;
import com.crime_report.modules.reportCase.category.UpdateCrimeCategoryCommand;
import com.crime_report.modules.reportCase.category.UpdateCrimeCategoryHandler;
import com.crime_report.modules.reportCase.category.ListAdminCrimeCategoriesQueryHandler;
import com.crime_report.modules.reportCase.category.AdminCategoryResponse;
import com.crime_report.modules.reportCase.category.CreateCategoryRequest;
import com.crime_report.modules.reportCase.category.UpdateCategoryRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.UUID;

/**
 * HTTP gate: {@code SecurityConfig} allows {@code ADMIN} role on {@code /api/internal/**}.
 * Fine-grained {@code @PreAuthorize} is enforced on each endpoint.
 */
@RestController
@RequestMapping("/api/internal/admin/categories")
public class AdminCategoryController {

	private final ListAdminCrimeCategoriesQueryHandler listHandler;
	private final CreateCrimeCategoryHandler createHandler;
	private final UpdateCrimeCategoryHandler updateHandler;
	private final DeactivateCrimeCategoryHandler deactivateHandler;

	public AdminCategoryController(ListAdminCrimeCategoriesQueryHandler listHandler,
			CreateCrimeCategoryHandler createHandler,
			UpdateCrimeCategoryHandler updateHandler,
			DeactivateCrimeCategoryHandler deactivateHandler) {
		this.listHandler = listHandler;
		this.createHandler = createHandler;
		this.updateHandler = updateHandler;
		this.deactivateHandler = deactivateHandler;
	}

	@PreAuthorize("hasAuthority('crime_category:manage')")
	@GetMapping
	public List<AdminCategoryResponse> list() {
		return listHandler.handle();
	}

	@PreAuthorize("hasAuthority('crime_category:manage')")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public AdminCategoryResponse create(@Valid @RequestBody CreateCategoryRequest request) {
		return createHandler.handle(new CreateCrimeCategoryCommand(
				request.code(),
				request.name(),
				request.description(),
				request.defaultUrgencyLevel(),
				request.baseUrgencyScore(),
				request.defaultDepartmentType(),
				request.active() == null || request.active(),
				request.enabledCriterionCodes()));
	}

	@PreAuthorize("hasAuthority('crime_category:manage')")
	@PatchMapping("/{categoryId}")
	public AdminCategoryResponse update(@PathVariable UUID categoryId,
			@Valid @RequestBody UpdateCategoryRequest request) {
		return updateHandler.handle(new UpdateCrimeCategoryCommand(
				categoryId,
				request.name(),
				request.description(),
				request.defaultUrgencyLevel(),
				request.baseUrgencyScore(),
				request.defaultDepartmentType(),
				request.active(),
				request.enabledCriterionCodes()));
	}

	@PreAuthorize("hasAuthority('crime_category:manage')")
	@DeleteMapping("/{categoryId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deactivate(@PathVariable UUID categoryId) {
		deactivateHandler.handle(new DeactivateCrimeCategoryCommand(categoryId));
	}
}
