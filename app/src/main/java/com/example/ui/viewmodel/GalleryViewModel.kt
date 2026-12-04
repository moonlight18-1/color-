package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AnimeArtwork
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
    val isImporting: Boolean = false,
    val importMessage: String? = null
)

class GalleryViewModel(
    private val repository: AnimeRepository
) : ViewModel() {

    private val selectedCategory = MutableStateFlow(AnimeCategory.ALL)
    private val isImporting = MutableStateFlow(false)
    private val importMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<GalleryUiState> = combine(
        repository.galleryItems,
        selectedCategory,
        isImporting,
        importMessage
    ) { items, category, importing, msg ->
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
            isImporting = importing,
            importMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = GalleryUiState()
    )

    fun selectCategory(category: AnimeCategory) {
        selectedCategory.value = category
    }

    fun importAnimeImage(uri: Uri, customTitle: String? = null, onImported: (AnimeArtwork) -> Unit) {
        viewModelScope.launch {
            isImporting.value = true
            val imported = repository.importCustomAnimeImage(uri, customTitle)
            isImporting.value = false
            if (imported != null) {
                onImported(imported)
            } else {
                importMessage.value = "Could not load the selected image. Please try another PNG or JPG."
            }
        }
    }

    fun clearImportMessage() {
        importMessage.value = null
    }

    fun resetProgress(artworkId: String) {
        viewModelScope.launch {
            repository.resetArtworkProgress(artworkId)
        }
    }

    fun deleteImportedArtwork(artworkId: String) {
        viewModelScope.launch {
            repository.deleteImportedArtwork(artworkId)
        }
    }

    class Factory(private val repository: AnimeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GalleryViewModel(repository) as T
        }
    }
}
