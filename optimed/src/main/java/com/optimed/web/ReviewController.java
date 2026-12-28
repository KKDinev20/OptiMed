package com.optimed.web;

import com.optimed.dto.ReviewRequest;
import com.optimed.dto.ReviewResponse;
import com.optimed.service.ReviewService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reviews")
@PreAuthorize("hasRole('PATIENT')")
@RequiredArgsConstructor
public class ReviewController {
  private final ReviewService reviewService;

  @PostMapping
  public ResponseEntity<String> leaveReview(
      @Valid @ModelAttribute ReviewRequest request, Principal principal) {
    // The reviewer is always the logged-in patient, never an id from the form.
    reviewService.leaveReview(request, principal.getName());
    return ResponseEntity.ok("Review submitted successfully!");
  }

  @GetMapping("/{doctorId}")
  public List<ReviewResponse> getDoctorReviews(@PathVariable UUID doctorId) {
    return reviewService.getDoctorReviews(doctorId).stream().map(ReviewResponse::from).toList();
  }
}
