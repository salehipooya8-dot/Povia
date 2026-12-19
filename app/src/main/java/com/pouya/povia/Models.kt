package com.pouya.povia

data class ChatMessage(val role: String, val text: String, val time: Long = System.currentTimeMillis())
