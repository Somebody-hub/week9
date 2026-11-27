package com.example.week9.integration;

import com.example.week9.BaseIntegrationTest;
import com.example.week9.dto.CreateTaskRequest;
import com.example.week9.exception.TagAlreadyExistsException;
import com.example.week9.model.TaskPriority;
import com.example.week9.repository.TaskRepository;
import com.example.week9.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
public class TransactionRollbackTest extends BaseIntegrationTest{
    @Autowired
    private TaskService taskService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TaskRepository repository;

    @BeforeEach
    void cleanUp() {repository.deleteAll();}

    @Test
    @DisplayName("Транзакция: падение на втором шаге откатывает всю транзакцию (в БД 0 записей)")
    void createWithTags_secondStepFails_rollsBackTransactionAndLeavesDatabaseEmpty() {
        List<String> tags = List.of("test", "test");
        CreateTaskRequest createRequest = new CreateTaskRequest("Task", "Description", TaskPriority.MEDIUM);

        assertThatThrownBy(() -> taskService.createWithTags(createRequest, tags)).isInstanceOf(TagAlreadyExistsException.class);
        Integer countTask = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM tasks", Integer.class);
        Integer countTags = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM task_tags", Integer.class);

        assertThat(countTask).isZero();
        assertThat(countTags).isZero();
    }

}
