package com.example.kjshelper.model

data class Przejazd(
    val id: Long = 0L,
    val zawodnikId: Long,
    val petla: Int,        // 1..3
    val odcinek: Int,      // 1..3 (OS1..OS3)
    val czasSekundy: Double,
    val karaSekundy: Double = 0.0
) {
    val czasCalkowity: Double
        get() = czasSekundy + karaSekundy
}