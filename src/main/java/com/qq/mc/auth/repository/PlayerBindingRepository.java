package com.qq.mc.auth.repository;

import com.qq.mc.auth.entity.PlayerBinding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlayerBindingRepository extends JpaRepository<PlayerBinding, String> {
    Optional<PlayerBinding> findByQqId(String qqId);

    // 模糊搜索：根据 mcName 或 qqId 查找
    java.util.List<PlayerBinding> findByMcNameLikeIgnoreCaseOrQqIdLike(String mcName, String qqId);

    Optional<PlayerBinding> findByName(String name);

    Optional<PlayerBinding> findByStudentId(Integer studentId);
}