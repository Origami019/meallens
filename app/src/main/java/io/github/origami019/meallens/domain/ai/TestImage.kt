package io.github.origami019.meallens.domain.ai

/**
 * A tiny bundled meal photo used only by the S-11 connection test. Keeping it
 * as a data URL means the probe never reads the user's photos or gallery.
 */
data class TestImage(val dataUrl: String)
