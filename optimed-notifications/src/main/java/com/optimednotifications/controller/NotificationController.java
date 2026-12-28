package com.optimednotifications.controller;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.*;

import com.optimednotifications.entity.*;
import com.optimednotifications.service.*;
import java.util.*;
import org.springframework.hateoas.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
  private final NotificationService notificationService;

  public NotificationController(NotificationService notificationService) {
    this.notificationService = notificationService;
  }

  @PostMapping
  public EntityModel<Notification> sendNotification(
      @RequestParam String email, @RequestParam String message) {
    Notification notification = notificationService.createNotification(email, message);
    return EntityModel.of(
        notification,
        linkTo(methodOn(NotificationController.class).getNotifications(email))
            .withRel("recipient-notifications"));
  }

  @GetMapping("/email/{email}")
  public CollectionModel<Notification> getNotifications(@PathVariable String email) {
    List<Notification> notifications = notificationService.getNotificationsForRecipient(email);
    return CollectionModel.of(
        notifications,
        linkTo(methodOn(NotificationController.class).getNotifications(email)).withSelfRel());
  }

  @PostMapping("/register")
  public void registerDoctorIfNotExists(@RequestParam String email) {
    notificationService.ensureRecipientExists(email);
  }
}
