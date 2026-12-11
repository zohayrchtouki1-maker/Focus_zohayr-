package com.example.cloud

enum class CloudSyncStatus {
    SIGNED_OUT,
    SYNCING,
    SYNCED,
    OFFLINE_PENDING,
    ERROR
}

data class CloudUserProfile(
    val uid: String,
    val email: String? = null,
    val displayName: String? = null,
    val photoUrl: String? = null
)

data class CloudTombstone(
    val id: String,
    val entityType: String,
    val deletedAtEpochMillis: Long
) {
    companion object {
        const val TYPE_ITEM = "ITEM"
        const val TYPE_TASK = "TASK"
        const val TYPE_SUBTASK = "SUBTASK"
        const val TYPE_PROJECT = "PROJECT"
        const val TYPE_FOLDER = "FOLDER"
        const val TYPE_TAG = "TAG"
        const val TYPE_FOCUS_RECORD = "FOCUS_RECORD"
        const val TYPE_PLANTED_TREE = "PLANTED_TREE"
    }
}

data class CloudSyncUiState(
    val user: CloudUserProfile? = null,
    val status: CloudSyncStatus = CloudSyncStatus.SIGNED_OUT,
    val lastSyncedAtMillis: Long = 0L,
    val statusMessage: String? = null,
    val isAuthInProgress: Boolean = false,
    val isErrorMessage: Boolean = false
) {
    val isSignedIn: Boolean
        get() = user != null && user.uid.isNotBlank()
}
