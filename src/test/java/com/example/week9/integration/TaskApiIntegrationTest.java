package com.example.week9.integration;

import com.example.week9.BaseIntegrationTest;
import com.example.week9.dto.AddTagRequest;
import com.example.week9.dto.CreateTaskRequest;
import com.example.week9.dto.TaskResponse;
import com.example.week9.dto.UpdateTaskStatusRequest;
import com.example.week9.model.TaskPriority;
import com.example.week9.model.TaskStatus;
import com.example.week9.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
class TaskApiIntegrationTest extends BaseIntegrationTest {
    @Autowired
    private RestTestClient restClient;

    @Autowired
    private TaskRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanUp() {repository.deleteAll();}

    @Test
    @DisplayName("1. Полный путь: создание задачи, чтение по ID, смена статуса и отображение в списке")
    void taskLifecycle_createReadUpdateStatus_reflectsInFilteredList() {
        CreateTaskRequest createRequest = new CreateTaskRequest("Тест 1", "Описание 1", TaskPriority.HIGH);

        TaskResponse response = restClient.post().uri("/api/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .body(createRequest)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(TaskResponse.class)
                .returnResult().getResponseBody();
        assertThat(response).isNotNull();
        Long taskId = response.id();

        restClient.get().uri("/api/tasks/{id}", taskId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Тест 1")
                .jsonPath("$.status").isEqualTo("NEW");

        UpdateTaskStatusRequest updateRequest = new UpdateTaskStatusRequest(TaskStatus.IN_PROGRESS);

        restClient.patch().uri("/api/tasks/{id}/status", taskId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(updateRequest)
                .exchange()
                .expectStatus().isOk();

        restClient.get().uri("/api/tasks?status=IN_PROGRESS")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content[0].id").isEqualTo(taskId)
                .jsonPath("$.content[0].status").isEqualTo("IN_PROGRESS");
    }

    @Test
    @DisplayName("2. Теги: повторный тег возвращает 409 Conflict и оставляет в базе ровно 1 запись")
    void addTag_duplicateTag_returns409AndKeepsSingleRowInDatabase() {
        CreateTaskRequest createRequest = new CreateTaskRequest("Task 1", "Description 1", TaskPriority.LOW);
        TaskResponse response = restClient.post().uri("/api/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .body(createRequest)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(TaskResponse.class)
                .returnResult().getResponseBody();
        assertThat(response).isNotNull();
        Long taskId = response.id();

        String tag = "test_tag";
        AddTagRequest tagRequest = new AddTagRequest(tag);
        restClient.post().uri("/api/tasks/{id}/tags", taskId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(tagRequest)
                .exchange()
                .expectStatus().isCreated();

        restClient.post().uri("/api/tasks/{id}/tags", taskId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(tagRequest)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("TAG_ALREADY_EXISTS");

        Integer tagsCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM task_tags WHERE task_id = ?", Integer.class, taskId
        );
        assertThat(tagsCount).isEqualTo(1);
    }

    @Test
    @DisplayName("3. Удаление: HTTP DELETE удаляет задачу и каскадно очищает теги в PostgreSQL")
    void deleteTask_viaHttp_deletesTaskAndCascadeTagsInDatabase() {
        CreateTaskRequest createRequest = new CreateTaskRequest("Task 1", "Description 1", TaskPriority.LOW);
        TaskResponse response = restClient.post().uri("/api/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .body(createRequest)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(TaskResponse.class)
                .returnResult().getResponseBody();
        assertThat(response).isNotNull();
        Long taskId = response.id();

        String tag = "test_tag";
        AddTagRequest tagRequest = new AddTagRequest(tag);
        restClient.post().uri("/api/tasks/{id}/tags", taskId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(tagRequest)
                .exchange()
                .expectStatus().isCreated();

        restClient.delete().uri("/api/tasks/{id}", taskId)
                .exchange()
                .expectStatus().isNoContent();

        Integer countTask = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM tasks WHERE id = ?", Integer.class, taskId);
        Integer countTags = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM task_tags WHERE task_id = ?", Integer.class, taskId);

        assertThat(countTask).isZero();
        assertThat(countTags).isZero();
    }

    @Test
    @DisplayName("4. Сортировка: несуществующее поле сортировки возвращает 400 Bad Request, а не 500")
    void getTasks_invalidSortProperty_returns400BadRequest() {
        restClient.get().uri("/api/tasks?sort=nonExistentProperty,desc")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.code").isEqualTo("INVALID_SORT_PROPERTY")
                .jsonPath("$.path").isEqualTo("/api/tasks");

    }
}
