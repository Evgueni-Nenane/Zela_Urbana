package mz.co.zelaurbana.dto;

import mz.co.zelaurbana.entity.Category;

public record ShortCategoryResponse(Long id, String name) {

    public static ShortCategoryResponse from(Category category) {
        return new ShortCategoryResponse(category.getCategoryId(), category.getName());
    }
}
