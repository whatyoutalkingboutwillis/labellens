package com.whatyoutalkingboutwillis.labellens.data

import androidx.compose.ui.graphics.Color

data class Verdict(val word: String, val color: Color)

/** Verdict from the OFFICIAL Nutri-Score grade, when the database provides one. */
fun verdictFor(grade: String?): Verdict? = when (grade?.lowercase()?.take(1)) {
    "a" -> Verdict("Excellent", Color(0xFF038141))
    "b" -> Verdict("Good", Color(0xFF85BB2F))
    "c" -> Verdict("Decent", Color(0xFFFECB02))
    "d" -> Verdict("Mediocre", Color(0xFFEE8100))
    "e" -> Verdict("Bad", Color(0xFFE63E11))
    else -> null
}

data class LensScore(val value: Int, val verdict: Verdict)

/**
 * Our own 0-100 score for products WITHOUT an official Nutri-Score (supplements,
 * coffee, incomplete nutrition tables). Same deduction philosophy as the scoring
 * schemes the big scanners use: UK FSA high/low thresholds + additive load,
 * small bonuses for fibre and protein.
 */
fun computeLensScore(p: OffProduct): LensScore? {
    val n = p.nutriments ?: return null
    val hasData = listOf(
        n.sugars100g, n.salt100g, n.saturatedFat100g, n.energyKcal100g
    ).any { it != null }
    if (!hasData) return null

    // Saturated fat can never exceed total fat, so a declared low total fat PROVES
    // the (undeclared) saturated fat is also low — stand in for it instead of
    // capping the score for data we can actually bound.
    val effectiveSatfat = n.saturatedFat100g ?: n.fat100g?.takeIf { it <= 1.5 }

    var score = 100
    n.sugars100g?.let {
        score -= when {
            it > 22.5 -> 25
            it > 10 -> 15
            it > 5 -> 8
            else -> 0
        }
    }
    n.salt100g?.let {
        score -= when {
            it > 1.5 -> 20
            it > 0.6 -> 12
            it > 0.3 -> 6
            else -> 0
        }
    }
    effectiveSatfat?.let {
        score -= when {
            it > 5 -> 20
            it > 2 -> 12
            it > 1.5 -> 6
            else -> 0
        }
    }
    n.energyKcal100g?.let {
        score -= when {
            it > 500 -> 15
            it > 250 -> 8
            else -> 0
        }
    }
    if (p.additivesTags.isNotEmpty()) score -= minOf(15, 3 * p.additivesTags.size)
    n.fiber100g?.takeIf { it > 3 }?.let { score += 5 }
    n.proteins100g?.takeIf { it > 10 }?.let { score += 5 }

    // Incomplete nutrition = capped confidence: never award Excellent/Good on a guess.
    if (n.sugars100g == null || n.salt100g == null || effectiveSatfat == null) {
        score = minOf(score, 59)
    }

    val v = score.coerceIn(0, 100)
    val verdict = when {
        v >= 80 -> Verdict("Excellent", Color(0xFF038141))
        v >= 60 -> Verdict("Good", Color(0xFF85BB2F))
        v >= 40 -> Verdict("Decent", Color(0xFFFECB02))
        v >= 20 -> Verdict("Mediocre", Color(0xFFEE8100))
        else -> Verdict("Bad", Color(0xFFE63E11))
    }
    return LensScore(v, verdict)
}

/** Best available verdict: official Nutri-Score first, computed score second. */
fun bestVerdict(p: OffProduct): Verdict? =
    verdictFor(p.nutriscoreGrade) ?: computeLensScore(p)?.verdict

internal fun nutritionFlags(p: OffProduct): List<Pair<Boolean, String>> {
    // (isPositive, text) rows for the Quick take card; UK FSA per-100g thresholds.
    // The displayed VALUE prefers per-serving figures when the record has them — those
    // are the numbers printed on the package.
    val rows = mutableListOf<Pair<Boolean, String>>()
    val n = p.nutriments
    val perServing = hasServingData(p)
    fun valueStr(servingVal: Double?, per100: Double): String = when {
        perServing && servingVal != null -> "${fmt(servingVal)} g per serving"
        else -> "${fmt(per100)} g / 100 g"
    }
    if (p.additivesTags.isEmpty()) rows.add(true to "No additives declared")
    n?.sugars100g?.let {
        val v = valueStr(n.sugarsServing, it)
        when {
            it < 5f -> rows.add(true to "Low sugar ($v)")
            it > 22.5f -> rows.add(false to "High sugar ($v)")
        }
    }
    n?.salt100g?.let {
        val v = valueStr(n.saltServing, it)
        when {
            it < 0.3f -> rows.add(true to "Low salt ($v)")
            it > 1.5f -> rows.add(false to "High salt ($v)")
        }
    }
    n?.saturatedFat100g?.let {
        val v = valueStr(n.saturatedFatServing, it)
        when {
            it < 1.5f -> rows.add(true to "Low saturated fat ($v)")
            it > 5f -> rows.add(false to "High saturated fat ($v)")
        }
    }
    n?.fiber100g?.takeIf { it > 3f }?.let {
        rows.add(true to "Good fibre (${valueStr(n.fiberServing, it)})")
    }
    n?.proteins100g?.takeIf { it > 10f }?.let {
        rows.add(true to "High protein (${valueStr(n.proteinsServing, it)})")
    }
    if (p.allergensTags.isNotEmpty()) {
        rows.add(false to "Contains: " + p.allergensTags.joinToString(", ") { prettyTag(it) })
    }
    if (n != null && n.sugars100g == null) {
        rows.add(false to "Sugar content not declared in the database")
    }
    return rows
}

internal fun fmt(d: Double): String =
    if (d == d.toLong().toDouble()) d.toLong().toString() else String.format("%.1f", d)

internal fun prettyTag(tag: String): String =
    tag.substringAfter("en:").replace('_', ' ').replaceFirstChar { it.uppercase() }
