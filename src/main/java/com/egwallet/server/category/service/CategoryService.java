package com.egwallet.server.category.service;

import com.egwallet.server.category.dto.*;
import com.egwallet.server.category.entity.Category;
import com.egwallet.server.category.repository.CategoryRepository;
import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.common.exception.*;
import com.egwallet.server.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserService userService;

    @Transactional(readOnly = true)
    public List<CategoryDto> getCategories(Long userId, TransactionType type) {
        return categoryRepository.findAllForUser(userId, type)
                .stream().map(this::toDto).toList();
    }

    @Transactional
    public CategoryDto createCategory(Long userId, CreateCategoryRequest request) {
        if (categoryRepository.existsByNameAndTypeAndUserId(
                request.getName(), request.getType(), userId)) {
            throw new ConflictException(
                "Catégorie déjà existante pour ce type", "CATEGORY_ALREADY_EXISTS");
        }
        var user = userService.findUserById(userId);
        Category category = Category.builder()
                .user(user).name(request.getName()).icon(request.getIcon())
                .color(request.getColor()).type(request.getType()).build();
        return toDto(categoryRepository.save(category));
    }

    @Transactional
    public CategoryDto updateCategory(Long userId, Long categoryId, UpdateCategoryRequest request) {
        Category category = findCategory(userId, categoryId);
        if (category.isGlobal()) throw new ForbiddenException(
                "Impossible de modifier une catégorie globale",
                "CANNOT_MODIFY_DEFAULT_CATEGORY");
        if (request.getName()  != null) category.setName(request.getName());
        if (request.getIcon()  != null) category.setIcon(request.getIcon());
        if (request.getColor() != null) category.setColor(request.getColor());
        return toDto(categoryRepository.save(category));
    }

    @Transactional
    public void deleteCategory(Long userId, Long categoryId) {
        Category category = findCategory(userId, categoryId);
        if (category.isGlobal()) throw new ForbiddenException(
                "Impossible de supprimer une catégorie globale",
                "CANNOT_DELETE_DEFAULT_CATEGORY");
        categoryRepository.delete(category);
    }

    public Category findById(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Catégorie introuvable", "CATEGORY_NOT_FOUND"));
    }

    private Category findCategory(Long userId, Long categoryId) {
        return categoryRepository.findByIdAndUserIdOrGlobal(categoryId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Catégorie introuvable"));
    }

    public CategoryDto toDto(Category c) {
        return CategoryDto.builder().id(c.getId()).name(c.getName())
                .icon(c.getIcon()).color(c.getColor()).type(c.getType())
                .isDefault(c.isDefault()).isGlobal(c.isGlobal()).build();
    }
}
