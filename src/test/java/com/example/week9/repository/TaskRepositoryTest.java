package com.example.week9.repository;

import com.example.week9.BaseIntegrationTest;
import com.example.week9.model.Task;
import com.example.week9.model.TaskPriority;
import com.example.week9.model.TaskStatus;
import com.example.week9.projection.StatusCount;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class TaskRepositoryTest extends BaseIntegrationTest {
    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("1. Поиск по статусу: возвращает только задачи с запрошенным статусом")
    void findAll_byStatusSpecification_returnsOnlyMatchingTasks() {
        Task task1 = new Task("Задача 1", "Описание 1", TaskPriority.LOW);
        Task task2 = new Task("Задача 2", "Описание 2", TaskPriority.HIGH);
        Task task3 = new Task("Задача 3", "Описание 3", TaskPriority.LOW);

        taskRepository.save(task1);
        taskRepository.save(task2);
        task3.changeStatus(TaskStatus.IN_PROGRESS);
        taskRepository.save(task3);
        taskRepository.flush();
        entityManager.clear();
        List<Task> result = taskRepository.findAll(TaskSpecifications.hasStatus(TaskStatus.NEW));

        assertThat(result)
                .hasSize(2)
                .allMatch(task -> task.getStatus() == TaskStatus.NEW);
    }

    @Test
    @DisplayName("2. Поиск по названию: не зависит от регистра и находит кириллицу")
    void findAll_byTitleIgnoreCase_returnsValidTasks() {
        Task task1 = new Task("Купить хлеб","Описание 1", TaskPriority.LOW);
        Task task2 = new Task("Испечь ХЛЕБ", "Описание 2", TaskPriority.HIGH);
        Task task3 = new Task("Помыть машину", "Описание 3", TaskPriority.LOW);

        taskRepository.save(task1);
        taskRepository.save(task2);
        taskRepository.save(task3);
        taskRepository.flush();
        entityManager.clear();

        List<Task> result = taskRepository.findAll(TaskSpecifications.titleContain("хЛеБ"));

        assertThat(result)
                .hasSize(2)
                .extracting(Task::getTitle)
                .containsExactlyInAnyOrder("Купить хлеб", "Испечь ХЛЕБ");
    }

    @Test
    @DisplayName("3. Статистика: агрегирующий запрос countByStatus возвращает верное число задач по статусам")
    void countByStatus_whenTasksExist_returnsCorrectCountsGroupedByStatus() {
        Task task1 = new Task("Задача 1","Описание 1", TaskPriority.LOW);
        Task task2 = new Task("Задача 2", "Описание 2", TaskPriority.HIGH);
        Task task3 = new Task("Задача 3", "Описание 3", TaskPriority.LOW);
        taskRepository.save(task1);
        taskRepository.save(task2);
        task3.changeStatus(TaskStatus.IN_PROGRESS);
        taskRepository.save(task3);
        taskRepository.flush();
        entityManager.clear();

        List<StatusCount> stats = taskRepository.countByStatus();

        assertThat(stats).hasSize(2);
        Map<TaskStatus, Long> countMap = stats.stream()
                .collect(Collectors.toMap(StatusCount::getStatus, StatusCount::getTotal));
        assertThat(countMap.get(TaskStatus.NEW)).isEqualTo(2L);
        assertThat(countMap.get(TaskStatus.IN_PROGRESS)).isEqualTo(1L);
    }

    @Test
    @DisplayName("4. Каскадное удаление: удаление задачи удаляет строки из таблицы task_tags")
    void deleteTask_tasksWithTags_tagsDeletedCascade() {
        Task task = new Task("Задача 1", "Описание", TaskPriority.HIGH);
        task.addTag("test_tag1");
        task.addTag("testTag2");
        task.addTag("anotherOne");
        Task savedTask = taskRepository.save(task);
        Long taskId = savedTask.getId();
        taskRepository.flush();
        entityManager.clear();

        Integer tagsCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM task_tags WHERE task_id = ?", Integer.class, taskId);
        assertThat(tagsCount).isEqualTo(3);

        taskRepository.deleteById(taskId);
        taskRepository.flush();
        entityManager.clear();

        Integer countAfter = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM task_tags WHERE task_id = ?", Integer.class, taskId);
        assertThat(countAfter).isZero();
    }

    @Test
    @DisplayName("5. Ограничение UNIQUE: повторная вставка дубликата пары (task_id, tag) вызывает DataIntegrityViolationException")
    void addTagRaw_duplicateTagForSameTask_throwsDataIntegrityViolationException() {
        Task task = new Task("Задача 1", "Описание", TaskPriority.HIGH);
        Task savedTask = taskRepository.save(task);
        Long taskId = savedTask.getId();
        taskRepository.flush();
        entityManager.clear();

        taskRepository.addTagRaw(taskId, "test_tag");
        assertThatThrownBy(() -> taskRepository.addTagRaw(taskId, "test_tag")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("6. N+1: выборка задач с тегами через @EntityGraph укладывается максимум в 2 SQL-запроса")
    void findAll_withEntityGraph_avoidsNPlusOneAndExecutesMaxTwoQueries() {
        Task task1 = new Task("Задача 1", "Описание 1", TaskPriority.LOW);
        task1.addTag("test_tag1");
        Task task2 = new Task("Задача 2", "Описание 2", TaskPriority.HIGH);
        task2.addTag("test_tag2");
        Task task3 = new Task("Задача 3", "Описание 3", TaskPriority.MEDIUM);
        task3.addTag("test_tag3");
        taskRepository.save(task1);
        taskRepository.save(task2);
        taskRepository.save(task3);
        taskRepository.flush();
        entityManager.clear();

        Statistics statistics = entityManager.unwrap(Session.class).getSessionFactory().getStatistics();
        statistics.clear();

        Specification<Task> allTasks = (root, query, cb) -> cb.conjunction();
        List<Task> result = taskRepository.findAll(allTasks);
        result.forEach(x -> x.getTags().size());
        assertThat(result).hasSize(3);

        long queryCount = statistics.getPrepareStatementCount();
        assertThat(queryCount).isLessThanOrEqualTo(2L);

        //Комментируем @BatchSize(size = 50) в Task
        //и @EntityGraph(attributePaths = "tags") в TaskRepository
        //для запуска N+1 запросов
    }

}