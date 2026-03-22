package com.easydocs.repository;

import com.easydocs.model.entity.TemplateEntity;
import com.easydocs.model.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TemplateRepository extends JpaRepository<TemplateEntity, Long> {
    List<TemplateEntity> findAllByUserOrderBySavedAtDesc(UserEntity user);
    Optional<TemplateEntity> findByIdAndUser(Long id, UserEntity user);
}
