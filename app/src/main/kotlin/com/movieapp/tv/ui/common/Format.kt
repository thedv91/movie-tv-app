package com.movieapp.tv.ui.common

import java.util.Locale

/**
 * A rating with one decimal and a dot, as the RN build's `toFixed(1)` prints it. The
 * device locale must not apply: a Vietnamese TV would otherwise show "8,4".
 */
fun formatRating(rating: Double): String = String.format(Locale.ROOT, "%.1f", rating)
