package com.qq.mc.auth.repository;

import com.qq.mc.auth.entity.PlayerBinding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlayerBindingRepository extends JpaRepository<PlayerBinding, String> {
    Optional<PlayerBinding> findByQqId(String qqId);

    // 模糊搜索：根据 mcName 或 qqId 查找
    @Query("SELECT b FROM PlayerBinding b WHERE " +
            "LOWER(b.mcName) LIKE LOWER(:query) OR " +
            "b.qqId LIKE :query OR " +
            "LOWER(b.qqNickname) LIKE LOWER(:query) OR " +
            "LOWER(b.name) LIKE LOWER(:query) OR " +
            "LOWER(b.school) LIKE LOWER(:query) OR " +
            "LOWER(b.grade) LIKE LOWER(:query) OR " +
            "LOWER(b.college) LIKE LOWER(:query) OR " +
            "LOWER(b.major) LIKE LOWER(:query) OR " +
            "LOWER(b.position) LIKE LOWER(:query)")
    List<PlayerBinding> searchAllStringFields(@Param("query") String query);

    Optional<PlayerBinding> findByName(String name);

    Optional<PlayerBinding> findByStudentId(Integer studentId);
}