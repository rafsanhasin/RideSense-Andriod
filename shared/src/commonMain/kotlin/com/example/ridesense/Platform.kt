package com.example.ridesense

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform