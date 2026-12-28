package com.optimed.entity;

import jakarta.persistence.Embeddable;
import java.time.LocalTime;
import lombok.*;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TimeSlot {
  private LocalTime startTime;
  private LocalTime endTime;
}
