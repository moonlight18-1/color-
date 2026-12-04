package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AnimeCategory
import com.example.data.repository.AnimeRepository
import com.example.data.repository.GalleryItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GalleryUiState(
    val allItems: List<GalleryItem> = emptyList(),
    val filteredItems: List<GalleryItem> = emptyList(),
    val selectedCategory: AnimeCategory = AnimeCategory.ALL,
    val completedCount: Int = 0,
    val inProgressCount: Int = 0,
    val statusMessage: String? = null
)

class GalleryViewModel(
    private val repository: AnimeRepository
) : ViewModel() {

    private val selectedCategory = MutableStateFlow(AnimeCategory.ALL)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<GalleryUiState> = combine(
        repository.galleryItems,
        selectedCategory,
        statusMessage
    ) { items, category, msg ->
        val filtered = if (category == AnimeCategory.ALL) {
            items
        } else {
            items.filter { it.artwork.category == category }
        }
        val completed = items.count { it.progress?.isCompleted == true }
        val inProgress = items.count {
            val p = it.progress
            p != null && p.filledCount > 0 && !p.isCompleted
        }
        GalleryUiState(
            allItems = items,
            filteredItems = filtered,
            selectedCategory = category,
            completedCount = completed,
            inProgressCount = inProgress,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GalleryUiState()
    )

    fun selectCategory(category: AnimeCategory) {
        selectedCategory.value = category
    }

    fun resetProgress(artworkId: String) {
        viewModelScope.launch {
            repository.resetArtworkProgress(artworkId)
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val count = repository.exportBackupToUri(uri)
                statusMessage.value = if (count > 0) {
                    "Backup saved for $count artwork(s)!"
                } else {
                    "Backup file created (no started artworks yet)."
                }
            } catch (e: Exception) {
                statusMessage.value = e.message ?: "Failed to export backup."
            }
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val count = repository.restoreBackupFromUri(uri)
                statusMessage.value = if (count > 0) {
                    "Restored progress for $count artwork(s)!"
                } else {
                    "No matching artworks found in backup file."
                }
            } catch (e: Exception) {
                statusMessage.value = e.message ?: "Could not read backup file."
            }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    class Factory(private val repository: AnimeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GalleryViewModel(repository) as T
        }
    }
}
