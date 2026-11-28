package com.example.davidsmonopoly

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
