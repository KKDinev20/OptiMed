package com.optimednotifications.repository;

import com.optimednotifications.entity.Recipient;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipientRepository extends JpaRepository<Recipient, UUID> {
  Optional<Recipient> findByEmail(String email);
}
