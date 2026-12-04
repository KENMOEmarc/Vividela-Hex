package ken.vivid.adapter.input.web;

import ken.vivid.adapter.input.web.dto.NotificationDto;
import ken.vivid.adapter.input.web.payloads.ApiResponse;
import ken.vivid.application.port.input.auth.GetCurrentUserUseCase;
import ken.vivid.application.port.input.notification.GetNotificationsUseCase;
import ken.vivid.application.port.input.notification.MarkNotificationReadUseCase;
import ken.vivid.domain.entities.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class NotificationController {
    private final GetNotificationsUseCase getNotificationsUseCase;
    private final MarkNotificationReadUseCase markNotificationReadUseCase;
    private final GetCurrentUserUseCase getCurrentUserUseCase;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<List<NotificationDto>>> myNotifications(Authentication authentication) {
        User actingUser = getCurrentUserUseCase.getCurrentUser(authentication.getName());
        List<NotificationDto> notifications = getNotificationsUseCase.getByRecipient(actingUser.getId())
                .stream().map(NotificationDto::from).toList();
        return ResponseEntity.ok(ApiResponse.success("Notifications", notifications));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<ApiResponse<NotificationDto>> markAsRead(@PathVariable Long id,
                                                                   Authentication authentication) {
        User actingUser = getCurrentUserUseCase.getCurrentUser(authentication.getName());
        NotificationDto notification = NotificationDto.from(
                markNotificationReadUseCase.markAsRead(actingUser.getId(), id));
        return ResponseEntity.ok(ApiResponse.success("Notification marked as read", notification));
    }
}
