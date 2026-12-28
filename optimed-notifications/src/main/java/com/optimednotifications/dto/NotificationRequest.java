package com.optimednotifications.dto;

import java.time.LocalDateTime;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@Builder
public class NotificationRequest {
  private String email;
  private String message;
  private LocalDateTime createdAt;
  private boolean isReceived;
  private String recipientType;
}
