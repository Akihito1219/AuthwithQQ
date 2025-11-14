package com.qq.mc.auth.repository;

import com.qq.mc.auth.entity.BindingCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BindingCodeRepository extends JpaRepository<BindingCode, Long> {
    Optional<BindingCode> findByCode(String code);
    Optional<BindingCode> findByMcName(String mcName);
    void deleteByMcName(String mcName);
}