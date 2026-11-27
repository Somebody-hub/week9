package com.example.week9.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TaskTest {
    @Test
    @DisplayName("1. Создание: новая задача всегда получает статус NEW")
    void newTask_always_hasStatusNew() {
        Task task = new Task("task", "description", TaskPriority.HIGH);

        assertThat(task).isNotNull();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.NEW);
        assertThat(task.getTitle()).isEqualTo("task");
    }

    @Test
    @DisplayName("2. Теги: дубликаты тегов игнорируются коллекцией Set")
    void addTag_duplicateTag_ignoredBySet() {
        Task task = new Task("task", "description", TaskPriority.HIGH);
        String tag = "testTag";
        task.addTag(tag);
        boolean accept = task.addTag(tag);
        assertThat(accept).isFalse();
        assertThat(task.getTags()).hasSize(1).containsExactly("testtag");
    }

    @ParameterizedTest(name = "Пустой заголовок: \"{0}\"")
    @ValueSource(strings = {"", "   "})
    @DisplayName("3. Валидация: пустой или пробельный заголовок вызывает исключение")
    void setTitle_emptyOrBlank_throwsIllegalArgumentException(String blankTitle) {
        assertThatThrownBy(() -> new Task(blankTitle, "description", TaskPriority.HIGH)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("4. Валидация: null-приоритет в конструкторе вызывает исключение")
    void setPriority_null_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> new Task("task", "description", null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("equals и hashCode: проверка всех возможных исходов ветвлений")
    void testEquals() {
        Task task1 = new Task("Task 1", "Desc", TaskPriority.LOW);
        Task task2 = new Task("Task 2", "Desc", TaskPriority.HIGH);
        assertThat(task1.equals(task1)).isTrue();
        assertThat(task1.equals(null)).isFalse();
        assertThat(task1.equals("Строка вместо задачи")).isFalse();
        Task anotherTask = new Task("Task 2", "Desc", TaskPriority.HIGH);
        assertThat(task1.equals(anotherTask)).isFalse();

        assertThat(task1.hashCode()).isEqualTo(task2.hashCode());
        assertThat(task1.hashCode()).isEqualTo(Task.class.hashCode());
    }

    @Test
    @DisplayName("removeTag: удаление тега")
    void testRemoveTag() {
        Task task = new Task("Title", "Desc", TaskPriority.LOW);
        task.addTag("tag1");
        task.addTag("tag2");

        task.removeTag("tag1");

        assertThat(task.getTags()).doesNotContain("tag1");
        assertThat(task.getTags()).contains("tag2");
    }

    @Test
    @DisplayName("Task.changeStatus: успешная смена статуса и выброс исключения при запрещенном переходе")
    void changeStatus_validAndInvalidTransitions() {
        Task task = new Task("Task", "Description", TaskPriority.HIGH); // статус NEW

        task.changeStatus(TaskStatus.IN_PROGRESS);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        task.changeStatus(TaskStatus.DONE);
        assertThat(task.getStatus()).isEqualTo(TaskStatus.DONE);
        assertThatThrownBy(() -> task.changeStatus(TaskStatus.NEW))
                .isInstanceOf(RuntimeException.class);
    }
}