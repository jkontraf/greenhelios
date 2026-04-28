package test02.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import test02.model.Property;

import java.util.List;
import java.util.Optional;

@Repository
public interface PropertyRepository extends JpaRepository<Property, Long> {
    Page<Property> findByUserId(Long userId, Pageable pageable);
    long countByUserId(Long userId);
    List<Property> findByUserId(Long userId);
    Optional<Property> findByIdAndUserId(Long id, Long userId);
}