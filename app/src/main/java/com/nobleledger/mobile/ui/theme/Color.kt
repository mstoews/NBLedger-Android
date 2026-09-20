package com.nobleledger.mobile.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * NobleLedger design tokens, ported from `Theme/NobleTokens.swift`.
 *
 * Single source for brand colour and the fund accents — screens should not
 * carry ad-hoc hex values.
 */

/** Emerald 700 — primary actions, active tab, accents. */
val NobleEmerald = Color(0xFF047857)

/** Emerald 600 — bright CTA on dark surfaces (login). */
val NobleEmeraldBright = Color(0xFF059669)

/** Emerald 800 — pressed/hover primary, gradient end. */
val NobleEmeraldHighlight = Color(0xFF065F46)

/** Deep emerald — hero gradient base. */
val NobleEmeraldDeep = Color(0xFF064E3B)

/** Emerald 50 — tinted icon chips, success banners, draft tags. */
val NobleEmeraldSoft = Color(0xFFECFDF5)

/** Emerald 300 — accent text on dark surfaces. */
val NobleEmeraldOnDark = Color(0xFF6EE7B7)

/** Slate 900 — dark profile/login surfaces. */
val NobleSlateInk = Color(0xFF0F172A)

/** Slate 600 — secondary icon strokes. */
val NobleSlate = Color(0xFF475569)

/** Slate 400 — muted text on dark surfaces. */
val NobleSlateMuted = Color(0xFF94A3B8)

/** Overdue / destructive / unbalanced. */
val NobleWarn = Color(0xFFDC2626)

/** Text on warn-soft backgrounds. */
val NobleWarnText = Color(0xFF991B1B)

/** Overdue pill background. */
val NobleWarnSoft = Color(0xFFFEE2E2)

/** Open / pending status. */
val NobleAmber = Color(0xFFD97706)

/** Text on amber-soft backgrounds. */
val NobleAmberText = Color(0xFF92400E)

/** Open/pending pill background. */
val NobleAmberSoft = Color(0xFFFEF3C7)

/** Receivables accent, "open receipts". */
val NobleBlue = Color(0xFF2563EB)

/** Special-assessment fund. */
val NoblePurple = Color(0xFF9333EA)

/** Fund accent by gl_funds code (OPER/RES/SPE per the seeded server data). */
fun nobleFundColor(code: String): Color = when (code.uppercase()) {
    "OPER", "OPERATING" -> NobleEmerald
    "RES", "RESERVE" -> NobleBlue
    "SPE", "SPECIAL" -> NoblePurple
    else -> NobleSlate
}

/** Emerald hero-card gradient (#064e3b → #047857). */
val NobleHeroGradient: Brush
    get() = Brush.linearGradient(listOf(NobleEmeraldDeep, NobleEmerald))

/** The login / lock-screen backdrop: ink → deep green → emerald. */
val NobleAuthGradient: Brush
    get() = Brush.linearGradient(
        0.0f to NobleSlateInk,
        0.55f to Color(0xFF123F33),
        1.0f to NobleEmeraldHighlight,
    )
