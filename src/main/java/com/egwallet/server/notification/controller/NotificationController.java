package com.egwallet.server.notification.controller;

import com.egwallet.server.common.response.ApiResponse;
import com.egwallet.server.common.response.PageResponse;
import com.egwallet.server.notification.dto.NotificationDto;
import com.egwallet.server.notification.service.NotificationService;
import com.egwallet.server.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final UserService userService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<NotificationDto>>> list(
            @AuthenticationPrincipal UserDetails ud,
            @RequestParam(required = false) Boolean isRead,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Notifications récupérées",
                notificationService.getNotifications(getUserId(ud), isRead, page, size)));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<ApiResponse<Void>> markRead(
            @AuthenticationPrincipal UserDetails ud, @PathVariable Long id) {
        notificationService.markAsRead(getUserId(ud), id);
        return ResponseEntity.ok(ApiResponse.success("Notification marquée comme lue"));
    }

    @PutMapping("/read-all")
    public ResponseEntity<ApiResponse<Void>> markAllRead(
            @AuthenticationPrincipal UserDetails ud) {
        notificationService.markAllAsRead(getUserId(ud));
        return ResponseEntity.ok(ApiResponse.success("Toutes les notifications marquées comme lues"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal UserDetails ud, @PathVariable Long id) {
        notificationService.delete(getUserId(ud), id);
        return ResponseEntity.ok(ApiResponse.success("Notification supprimée"));
    }

    private Long getUserId(UserDetails ud) {
        return userService.findUserByEmail(ud.getUsername()).getId();
    }
}
