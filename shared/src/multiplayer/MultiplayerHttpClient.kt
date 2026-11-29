package com.example.davidsmonopoly.multiplayer

import io.ktor.client.HttpClient

expect fun createPlatformHttpClient(): HttpClient
