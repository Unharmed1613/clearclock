package de.privat.uhr.ui.theme

import de.privat.uhr.core.format.tightDigits
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Große Ziffern mit tabellarischen Zahlen, damit beim Zählen nichts springt. */
fun digitsStyle(size: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontSize = size.sp,
    lineHeight = (size * 1.1f).sp,
    fontWeight = weight,
    fontFeatureSettings = "tnum",
    letterSpacing = if (tightDigits()) (-0.02f * size).sp else 0.sp,
)
