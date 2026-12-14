package com.example.kjshelper.model

data class Zawodnik(
    val id: Long = 0L,
    val imieNazwisko: String,
    val kodStartowy: String,
    val klasa: KlasaStartowa,
    val testowyZaliczony: Boolean = false
)