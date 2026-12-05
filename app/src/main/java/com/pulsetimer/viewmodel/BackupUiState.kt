package com.pulsetimer.viewmodel

import com.pulsetimer.data.backup.HistoryBackup
import com.pulsetimer.data.backup.WorkoutsBackup

/**
 * Состояние операций с резервными копиями.
 *
 * Живёт во ViewModel, а не в экране: чтение файла и импорт не должны
 * обрываться при повороте устройства.
 */
sealed interface BackupUiState {

    /** Ничего не происходит. */
    data object Idle : BackupUiState

    /** Идёт файловая операция; [message] показывается в разделе «Данные». */
    data class Running(val message: String) : BackupUiState

    /** Файл тренировок прочитан — ждём подтверждения импорта. */
    data class WorkoutsPreview(val backup: WorkoutsBackup) : BackupUiState

    /** Файл истории прочитан — ждём подтверждения импорта. */
    data class HistoryPreview(val backup: HistoryBackup) : BackupUiState

    /** Одноразовое сообщение: экран показывает его и сбрасывает состояние. */
    data class Message(val text: String) : BackupUiState
}
