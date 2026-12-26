package mz.co.zelaurbana.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import mz.co.zelaurbana.dto.CategoryResponse;
import mz.co.zelaurbana.dto.CreateCategoryRequest;
import mz.co.zelaurbana.dto.UpdateCategoryRequest;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.service.CategoryService;

@RestController
@RequestMapping("/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<CategoryResponse> list() {
        return categoryService.getAllCategories().stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public CategoryResponse getById(@PathVariable Long id) {
        return CategoryResponse.from(categoryService.getCategoryById(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(@AuthenticationPrincipal User actor,
            @RequestBody CreateCategoryRequest request) {
        return CategoryResponse.from(categoryService.createCategory(actorId(actor), request));
    }

    @PutMapping("/{id}")
    public CategoryResponse update(@AuthenticationPrincipal User actor,
            @PathVariable Long id, @RequestBody UpdateCategoryRequest request) {
        return CategoryResponse.from(categoryService.updateCategory(actorId(actor), id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User actor, @PathVariable Long id) {
        categoryService.deleteCategory(actorId(actor), id);
    }

    private static Long actorId(User actor) {
        return actor == null ? null : actor.getUserId();
    }
}
