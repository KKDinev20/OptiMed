package com.optimed.scheduler;

import com.optimed.entity.Appointment;
import com.optimed.entity.enums.AppointmentStatus;
import com.optimed.exception.GlobalExceptionHandler;
import com.optimed.repository.AppointmentRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;

@Component
@RequiredArgsConstructor
public class AppointmentScheduler {
    private static final org.slf4j.Logger logger = LoggerFactory.getLogger(AppointmentScheduler.class);
    private final AppointmentRepository appointmentRepository;

    @Scheduled(cron = "0 0 * * * ?")
    public void autoCancelExpiredAppointments() {
        LocalDateTime threshold = LocalDateTime.now().minusHours(24);
        List<Appointment> expiredAppointments = appointmentRepository.findExpiredAppointments(AppointmentStatus.BOOKED, threshold);

        for (Appointment appointment : expiredAppointments) {
            appointment.setStatus(AppointmentStatus.CANCELED);
            appointmentRepository.save(appointment);
        }

        logger.info("Auto-canceled {} expired appointments at {}", expiredAppointments.size(), LocalDateTime.now());
    }
}
