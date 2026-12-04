package com.example.data.model

enum class AnimeCategory(val displayName: String) {
    ALL("All"),
    SCHOOL("School Life"),
    PORTRAIT("Portraits"),
    FANTASY("Fantasy"),
    CUSTOM("My Imports")
}

enum class ColoringDifficulty(
    val displayName: String,
    val colorCount: Int,
    val minRegionRatio: Float,
    val description: String
) {
    RELAXED(
        displayName = "Relaxed",
        colorCount = 16,
        minRegionRatio = 0.00048f,
        description = "Larger regions for quick, cozy coloring"
    ),
    CLASSIC(
        displayName = "Classic",
        colorCount = 24,
        minRegionRatio = 0.00025f,
        description = "Balanced anime shading and crisp details"
    ),
    MASTER(
        displayName = "Master",
        colorCount = 36,
        minRegionRatio = 0.00014f,
        description = "Rich highlights, eyes, and intricate hair strands"
    );

    companion object {
        fun fromName(name: String?): ColoringDifficulty {
            return entries.firstOrNull { it.name == name } ?: CLASSIC
        }
    }
}

data class AnimeArtwork(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: AnimeCategory,
    val assetPath: String? = null,
    val uriString: String? = null,
    val recommendedDifficulty: ColoringDifficulty = ColoringDifficulty.CLASSIC,
    val isUserImported: Boolean = false,
    val tags: List<String> = emptyList()
)
