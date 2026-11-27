package com.example.week9.repository;


import com.example.week9.model.Task;
import com.example.week9.projection.PriorityCount;
import com.example.week9.projection.StatusCount;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;


public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {
    @EntityGraph(attributePaths = "tags")
    Optional<Task> findWithTagsById(Long id);

    @Override
    @EntityGraph(attributePaths = "tags")
    List<Task> findAll(Specification<Task> spec);

    @Query("select t.status as status, count(t) as total from Task t group by t.status")
    List<StatusCount> countByStatus();

    @Query("select t.priority as priority, count(t) as total from Task t group by t.priority")
    List<PriorityCount> countByPriority();

    @Modifying
    @Transactional
    @Query(value = "INSERT INTO task_tags (task_id, tag) VALUES (:taskId, :tag)", nativeQuery = true)
    void addTagRaw(@Param("taskId") Long taskId, @Param("tag") String tag);
}
