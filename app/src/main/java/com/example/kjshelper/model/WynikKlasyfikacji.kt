package com.example.kjshelper.model

data class WynikKlasyfikacji(
    val zawodnik: Zawodnik,
    val zakwalifikowany: Boolean,
    val sredniaCzas: Double?,
    val sumaKar: Double,
    val liczbaPrzejazdow: Int,
    val statusOpis: String
)