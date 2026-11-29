package com.example.davidsmonopoly.multiplayer

data class FirebaseConfig(
    val projectId: String,
    val apiKey: String,
    val databaseId: String = "(default)",
) {
    val firestoreDocumentsBaseUrl: String
        get() = "https://firestore.googleapis.com/v1/projects/$projectId/databases/$databaseId/documents"

    val anonymousSignUpUrl: String
        get() = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$apiKey"

    val tokenRefreshUrl: String
        get() = "https://securetoken.googleapis.com/v1/token?key=$apiKey"

    companion object {
        val Default = FirebaseConfig(
            projectId = "nebula-frontier-mp-2026",
            apiKey = "AIzaSyCD6QCF5QJDudaq5TSm6nbX09UiFqvU3Z0",
            databaseId = "(default)",
        )
    }
}
