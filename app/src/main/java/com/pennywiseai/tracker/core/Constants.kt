package com.pennywiseai.tracker.core

/**
 * Application-wide constants to avoid hardcoded values
 */
object Constants {

    /**
     * SMS Processing Configuration
     */
    object SmsProcessing {
        /** Stored in [last_scan_period] when SMS scan period is set to all time. */
        const val SCAN_PERIOD_ALL_TIME = -1

        /** Stored in [last_scan_period] when SMS scan period is a custom start date. */
        const val SCAN_PERIOD_CUSTOM_DATE = -2
    }

    /**
     * LLM Model Configuration
     *
     * The chat model is distributed from a **versioned, immutable object key**
     * and verified against a pinned SHA-256 before it is ever loaded. To publish
     * a new model: upload it under a fresh [MODEL_VERSION] key (never overwrite an
     * existing version in place), then bump [MODEL_VERSION] and [MODEL_SHA256]
     * together. This makes a silently-swapped model impossible to ship.
     */

}
