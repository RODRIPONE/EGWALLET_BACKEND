package com.egwallet.server.category.controller;

import com.egwallet.server.category.dto.*;
import com.egwallet.server.category.service.CategoryService;
import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.common.response.ApiResponse;
import com.egwallet.server.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<CategoryDto>>> getCategories(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam(required = false) TransactionType type) {
        Long userId = getUserId(ud);
        return ResponseEntity.ok(ApiResponse.success("Catégories récupérées",
                categoryService.getCategories(userId, type)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CategoryDto>> create(
            @AuthenticationPrincipal UserDetails ud,
            @Valid @RequestBody CreateCategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Catégorie créée",
                        categoryService.createCategory(getUserId(ud), request)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CategoryDto>> update(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id,
            @Valid @RequestBody UpdateCategoryRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Catégorie mise à jour",
                categoryService.updateCategory(getUserId(ud), id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal UserDetails ud,
            @PathVariable Long id) {
        categoryService.deleteCategory(getUserId(ud), id);
        return ResponseEntity.ok(ApiResponse.success(
                "Catégorie supprimée. Transactions rattachées à la catégorie par défaut."));
    }

    private Long getUserId(UserDetails ud) {
        return userService.findUserByEmail(ud.getUsername()).getId();
    }
}
