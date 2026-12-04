package com.example.data.model

enum class AnimeCategory(val displayName: String) {
    ALL("All"),
    SCHOOL("School Life"),
    PORTRAIT("Portraits"),
    FANTASY("Fantasy")
}

enum class ColoringDifficulty(
    val displayName: String,
    val colorCount: Int,
    val minRegionRatio: Float,
    val description: String
) {
    RELAXED(
        displayName = "Relaxed",
        colorCount = 20,
        minRegionRatio = 0.00038f,
        description = "Clean, spacious regions for relaxing mobile coloring"
    ),
    CLASSIC(
        displayName = "Classic",
        colorCount = 30,
        minRegionRatio = 0.00022f,
        description = "Rich anime colors with crisp shading & eye highlights"
    ),
    MASTER(
        displayName = "Master",
        colorCount = 45,
        minRegionRatio = 0.00013f,
        description = "Studio-grade gradients, reflections, and fine hair strands"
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
