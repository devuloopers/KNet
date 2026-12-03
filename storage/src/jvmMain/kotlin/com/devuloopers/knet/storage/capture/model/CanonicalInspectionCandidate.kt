package com.devuloopers.knet.storage.capture.model

/** Minimal stored exchange identity and lifecycle state used to schedule semantic inspection. */
data class CanonicalInspectionCandidate(
    /** Canonical exchange identifier. */
    val id: String,
    /** Stored exchange lifecycle state, which changes as request and response data arrive. */
    val state: String,
)
