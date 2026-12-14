package com.example.kjshelper.model

enum class KlasaStartowa(val displayName: String) {
    JUNIOR("Junior"),
    FWD_STREET("FWD Street"),
    FWD_PRO("FWD Pro"),
    RWD_STREET("RWD Street"),
    RWD_PRO("RWD Pro"),
    AWD_STREET("AWD Street"),
    AWD_PRO("AWD Pro");

    companion object {
        fun fromNameOrDefault(name: String): KlasaStartowa {
            return entries.firstOrNull { it.name == name } ?: FWD_STREET
        }
    }
}