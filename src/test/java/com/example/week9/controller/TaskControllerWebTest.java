package com.example.week9.controller;

import com.example.week9.dto.*;
import com.example.week9.exception.ApiExceptionHandler;
import com.example.week9.exception.StatusTransitionException;
import com.example.week9.exception.TagAlreadyExistsException;

import com.example.week9.model.TaskPriority;
import com.example.week9.model.TaskStatus;
import com.example.week9.service.TaskService;
import org.junit.jupiter.api.DisplayName;
import org.springframework.http.MediaType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskController.class)
@Import(ApiExceptionHandler.class)
class TaskControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private TaskService taskService;

    @Test
    @DisplayName("GET /api/tasks?status=NEW: возвращает 200 OK и отфильтрованный список задач")
    void getTasks_filterByStatus_returns200AndMatchingTasks() throws Exception { //помоги придумать название
        TaskResponse taskResponse = new TaskResponse(1L, "Week 9", "Learn Mockito", TaskPriority.HIGH, TaskStatus.NEW, Set.of());
        TaskPageResponse taskPageResponse = new TaskPageResponse(List.of(taskResponse), 1, 1, 1L, 1);
        when(taskService.getTasks(eq(TaskStatus.NEW), any(), any(), any(), any())).thenReturn(taskPageResponse);

        mockMvc.perform(get("/api/tasks").param("status", "NEW"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("NEW"));
    }

    @Test
    @DisplayName("GET /api/tasks?status=UNKNOWN_STATUS: неизвестный статус отдает 400, а не 500.")
    void getTask_unknownFilter_return400StatusAndException() throws Exception {
        mockMvc.perform(get("/api/tasks").param("status", "UNKNOWN_STATUS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.path").value("/api/tasks"));
    }

    @Test
    @DisplayName("POST создания: 201 с Location")
    void postTask_validObject_returns201AndLocation() throws Exception {
        CreateTaskRequest createRequest = new CreateTaskRequest("Week 9", "Learn Mockito", TaskPriority.HIGH);
        TaskResponse response = new TaskResponse(1L, "Week 9", "Learn Mockito", TaskPriority.HIGH, TaskStatus.NEW, Set.of());
        when(taskService.create(any(CreateTaskRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/tasks/1"))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.title").value("Week 9"));

        ArgumentCaptor<CreateTaskRequest> captor = ArgumentCaptor.forClass(CreateTaskRequest.class);
        verify(taskService).create(captor.capture());
        CreateTaskRequest captorRequest = captor.getValue();
        assertThat(captorRequest.title()).isEqualTo("Week 9");
        assertThat(captorRequest.priority()).isEqualTo(TaskPriority.HIGH);
    }

    @Test
    @DisplayName("POST создания: 400 на пустой title")
    void postTask_invalidTitle_return400andException() throws Exception {
        CreateTaskRequest createRequest = new CreateTaskRequest("", "Learn Mockito", TaskPriority.HIGH);
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.path").value("/api/tasks"));

        verifyNoInteractions(taskService);
    }

    @Test
    @DisplayName("PATCH статуса: 200 на разрешенный переход")
    void patchTask_validTaskAndStatus_returns200AndUpdateStatus() throws Exception {
        Long taskId = 1L;
        UpdateTaskStatusRequest updateRequest = new UpdateTaskStatusRequest(TaskStatus.IN_PROGRESS);
        TaskResponse response = new TaskResponse(1L, "Week 9", "Learn Mockito", TaskPriority.HIGH, TaskStatus.IN_PROGRESS, Set.of());
        when(taskService.updateStatus(eq(taskId), any())).thenReturn(response);

        mockMvc.perform(patch("/api/tasks/{id}/status", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("PATCH статуса: 400 на запрещенный переход")
    void patchTask_unacceptableChangeStatus_returns400AndException() throws Exception {
        Long taskId = 1L;
        UpdateTaskStatusRequest updateRequest = new UpdateTaskStatusRequest(TaskStatus.DONE);
        when(taskService.updateStatus(eq(taskId), any())).thenThrow(new StatusTransitionException(TaskStatus.NEW, TaskStatus.DONE));

        mockMvc.perform(patch("/api/tasks/{id}/status", taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"))
                .andExpect(jsonPath("$.path").value("/api/tasks/1/status"));
    }

    @Test
    @DisplayName("Теги: 201 на добавление")
    void patchTag_validTag_returns201AndAddTag() throws Exception {
        String testTag = "test_tag";
        Long taskId = 1L;
        AddTagRequest addRequest = new AddTagRequest(testTag);
        TaskResponse response = new TaskResponse(1L, "Week 9", "Learn Mockito", TaskPriority.HIGH, TaskStatus.IN_PROGRESS, Set.of(testTag));
        when(taskService.addTag(eq(taskId), any())).thenReturn(response);

        mockMvc.perform(post("/api/tasks/{id}/tags", taskId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(addRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tags[0]").value(testTag))
                .andExpect(jsonPath("$.id").value(taskId));
    }

    @Test
    @DisplayName("Тэги: 409 на повтор")
    void patchTag_validTagDublicate_returns409AndException() throws Exception{
        String testTag = "test_tag";
        Long taskId = 1L;
        AddTagRequest addRequest = new AddTagRequest(testTag);
        when(taskService.addTag(eq(taskId), any())).thenThrow(new TagAlreadyExistsException(testTag));

        mockMvc.perform(post("/api/tasks/{id}/tags", taskId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(addRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TAG_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.path").value("/api/tasks/1/tags"));
    }

    @Test
    @DisplayName("Тэги: 204 на удаление")
    void deleteTag_validTag_returns204NoContent() throws Exception{
        String testTag = "test_tag";
        Long taskId = 1L;

        mockMvc.perform(delete("/api/tasks/{id}/tags/{tag}", taskId, testTag)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNoContent());

        verify(taskService).removeTag(taskId, testTag);
    }
}