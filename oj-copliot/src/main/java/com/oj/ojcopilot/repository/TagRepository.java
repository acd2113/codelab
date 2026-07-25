package com.oj.ojcopilot.repository;

import com.oj.ojcopilot.pojo.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TagRepository extends JpaRepository<Tag, Integer> {
    Optional<Tag> findByName(String name);
    List<Tag> findByCategoryOrderByNameAsc(String category);
    List<Tag> findAllByOrderByCategoryAscNameAsc();
}
