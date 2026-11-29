package com.example.davidsmonopoly

interface Platform {
    val name: String
    val isDesktop: Boolean get() = false
    val defaultServerUrl: String get() = "Firebase Cloud Firestore"
}

expect fun getPlatform(): Platform
