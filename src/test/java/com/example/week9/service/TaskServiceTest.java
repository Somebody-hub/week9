package com.example.week9.service;

import com.example.week9.dto.TaskResponse;
import com.example.week9.dto.TaskStatisticsResponse;
import com.example.week9.dto.UpdateTaskPriorityRequest;
import com.example.week9.exception.TagAlreadyExistsException;
import com.example.week9.exception.TaskNotFoundException;
import com.example.week9.model.Task;
import com.example.week9.model.TaskPriority;
import com.example.week9.model.TaskStatus;
import com.example.week9.projection.PriorityCount;
import com.example.week9.projection.StatusCount;
import com.example.week9.repository.TaskRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {
    @Mock
    private TaskRepository taskRepository;

    @InjectMocks
    private TaskService taskService;

    @Test
    @DisplayName("Смена приоритетов: возвращает DTO с новым приоритетом. Репозиторий вызван один раз")
    void updatePriority_taskExist_updatesPriorityAndCallsRepoOnce() {
        Long taskId = 1L;
        Task task = new Task("Week 9", "Learn Mockito", TaskPriority.LOW);
        UpdateTaskPriorityRequest updateRequest = new UpdateTaskPriorityRequest(TaskPriority.HIGH);
        when(taskRepository.findWithTagsById(taskId)).thenReturn(Optional.of(task));

        TaskResponse response = taskService.updatePriority(taskId, updateRequest);

        assertThat(response).isNotNull();
        assertThat(response.priority()).isEqualTo(TaskPriority.HIGH);
        assertThat(task.getPriority()).isEqualTo(TaskPriority.HIGH);
        verify(taskRepository, times(1)).findWithTagsById(taskId);
        verifyNoMoreInteractions(taskRepository);
    }

    @Test
    @DisplayName("Добавление тега к несуществующей задаче: исключение, save не вызывался")
    void updateTag_taskNotExist_ThrowException_saveNotCall() {
        Long taskId = 999L;
        String taskTag = "test_tag";

        when(taskRepository.findWithTagsById(taskId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.addTag(taskId, taskTag)).isInstanceOf(TaskNotFoundException.class);
        verify(taskRepository).findWithTagsById(taskId);
        verify(taskRepository, never()).save(any());
        verifyNoMoreInteractions(taskRepository);
    }

    @Test
    @DisplayName("Повторный тег: исключение конфликта, состояние задачи не изменилось")
    void updateTag_taskExist_TagAlreadyExist_ThrowException_taskNotUpdate() {
        Long taskId = 1L;
        String taskTag = "test_tag";
        Task task = new Task("Week 9", "Learn Mockito", TaskPriority.HIGH);
        task.addTag(taskTag);

        when(taskRepository.findWithTagsById(taskId)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> taskService.addTag(taskId, taskTag)).isInstanceOf(TagAlreadyExistsException.class);
        assertThat(task.getTags()).hasSize(1).containsExactly("test_tag");
        verify(taskRepository, times(1)).findWithTagsById(taskId);
        verify(taskRepository, never()).save(any());
        verifyNoMoreInteractions(taskRepository);
    }

    @Test
    @DisplayName("Удаление задачи: проверить через verify, что вызван deleteById именно с тем id, который пришел.")
    void deleteTask_taskExistThenDeleted_verifyId() {
        Long taskId = 1L;
        Task task = new Task("Week 9", "Learn Mockito", TaskPriority.HIGH);
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));

        taskService.deleteById(taskId);

        verify(taskRepository).findById(taskId);
        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).delete(taskCaptor.capture());
        Task capturetedTask = taskCaptor.getValue();
        assertThat(capturetedTask.getTitle()).isEqualTo("Week 9");
        assertThat(capturetedTask).isSameAs(task);
    }

    @Test
    @DisplayName("getStatistics: корректно агрегирует данные из репозитория и заполняет дефолтные нули")
    void getStatistics_returnsAggregatedCounts() {
        StatusCount newStatusCount = mock(StatusCount.class);
        when(newStatusCount.getStatus()).thenReturn(TaskStatus.NEW);
        when(newStatusCount.getTotal()).thenReturn(5L);

        StatusCount doneStatusCount = mock(StatusCount.class);
        when(doneStatusCount.getStatus()).thenReturn(TaskStatus.DONE);
        when(doneStatusCount.getTotal()).thenReturn(2L);

        PriorityCount highPriorityCount = mock(PriorityCount.class);
        when(highPriorityCount.getPriority()).thenReturn(TaskPriority.HIGH);
        when(highPriorityCount.getTotal()).thenReturn(7L);

        when(taskRepository.countByStatus()).thenReturn(List.of(newStatusCount, doneStatusCount));
        when(taskRepository.countByPriority()).thenReturn(List.of(highPriorityCount));


        TaskStatisticsResponse response = taskService.getStatistics();
        assertThat(response).isNotNull();

        assertThat(response.byStatus().get(TaskStatus.NEW)).isEqualTo(5L);
        assertThat(response.byStatus().get(TaskStatus.DONE)).isEqualTo(2L);

        assertThat(response.byStatus().get(TaskStatus.IN_PROGRESS)).isEqualTo(0L);
        assertThat(response.byStatus().get(TaskStatus.CANCELLED)).isEqualTo(0L);
        assertThat(response.byPriority().get(TaskPriority.HIGH)).isEqualTo(7L);
        assertThat(response.byPriority().get(TaskPriority.LOW)).isEqualTo(0L);
        assertThat(response.byPriority().get(TaskPriority.MEDIUM)).isEqualTo(0L);
    }
}