package mz.co.zelaurbana.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mz.co.zelaurbana.config.security.Permissions;
import mz.co.zelaurbana.dto.CreateCategoryRequest;
import mz.co.zelaurbana.dto.UpdateCategoryRequest;
import mz.co.zelaurbana.entity.AuditAction;
import mz.co.zelaurbana.entity.Category;
import mz.co.zelaurbana.entity.User;
import mz.co.zelaurbana.exception.BadRequestException;
import mz.co.zelaurbana.exception.ResourceNotFoundException;
import mz.co.zelaurbana.repository.CategoryRepository;

@Service
public class CategoryService {

    private static final int NAME_MAX_LENGTH = 45;
    private static final int DESCRIPTION_MAX_LENGTH = 255;

    private final CategoryRepository categoryRepository;
    private final AccessService accessService;
    private final AuditService auditService;

    public CategoryService(CategoryRepository categoryRepository, AccessService accessService,
            AuditService auditService) {
        this.categoryRepository = categoryRepository;
        this.accessService = accessService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Category getCategoryById(Long id) {
        return findCategory(id);
    }

    @Transactional
    public Category createCategory(Long actorId, CreateCategoryRequest request) {
        User actor = accessService.requirePermission(actorId, Permissions.MANAGE_CATEGORIES);
        if (request == null) {
            throw new BadRequestException("Dados da categoria são obrigatórios");
        }
        Category category = new Category();
        category.setName(requiredText(request.name(), "name", NAME_MAX_LENGTH));
        category.setDescription(requiredText(request.description(), "description", DESCRIPTION_MAX_LENGTH));

        Category saved = categoryRepository.save(category);
        auditService.record(actor, AuditAction.CATEGORY_CREATED,
                "Category: " + saved.getCategoryId(),
                "Criada categoria " + saved.getName());
        return saved;
    }

    @Transactional
    public Category updateCategory(Long actorId, Long id, UpdateCategoryRequest request) {
        User actor = accessService.requirePermission(actorId, Permissions.MANAGE_CATEGORIES);
        if (request == null) {
            throw new BadRequestException("Dados da categoria são obrigatórios");
        }
        Category category = findCategory(id);

        if (request.name() != null) {
            category.setName(requiredText(request.name(), "name", NAME_MAX_LENGTH));
        }
        if (request.description() != null) {
            category.setDescription(requiredText(request.description(), "description", DESCRIPTION_MAX_LENGTH));
        }

        Category saved = categoryRepository.save(category);
        auditService.record(actor, AuditAction.CATEGORY_UPDATED,
                "Category: " + saved.getCategoryId(),
                "Actualizada categoria " + saved.getName());
        return saved;
    }

    @Transactional
    public void deleteCategory(Long actorId, Long id) {
        User actor = accessService.requirePermission(actorId, Permissions.MANAGE_CATEGORIES);
        Category category = findCategory(id);
        categoryRepository.delete(category);
        auditService.record(actor, AuditAction.CATEGORY_DELETED, "Category: " + id,
                "Removida categoria " + category.getName());
    }

    private Category findCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoria não encontrada: " + id));
    }

    private static String requiredText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException("O campo '" + field + "' é obrigatório");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(
                    "O campo '" + field + "' deve ter no máximo " + maxLength + " caracteres");
        }
        return trimmed;
    }
}
